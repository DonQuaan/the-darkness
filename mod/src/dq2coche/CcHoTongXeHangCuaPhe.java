package dq2coche;

import dq2nen.*;
import dqchung.*;
import java.util.*;
import java.util.function.IntPredicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/** Hộ tống xe hàng của phe: một con la chở hàng đi một đoạn ngắn, chỉ chịu đi ở chỗ sáng; giữ nó sống tới đích thì nhận hàng của phe. */
public final class CcHoTongXeHangCuaPhe implements CoChe {
	private static final String XE = "dq2.coche.xehang";
	static final String[] PHE = {"Thợ Săn", "Thợ Rèn", "Học Giả"};
	private final Map<UUID, XeHang.Chuyen> di = new HashMap<>();

	@Override
	public void mo(KhungCoChe k) {
		int dai = k.nguyen("dai", 40), sang = k.nguyen("sang", 8), soPhuc = k.nguyen("phuc", 2), moiDot = k.nguyen("moi_dot", 2), toiDa = k.nguyen("toi_da", 6);
		int hoi = k.nguyen("hoi", 1200), tran = k.nguyen("tran_gio", 3), moiBac = k.nguyen("bac", 5), tro = k.nguyen("tro", 6);
		// con la không cưỡi, cho ăn hay chất rương được (thuần được nó thì đồ trong rương mất theo lúc xe đi); chỉ còn buộc và tháo dây dắt
		UseEntityCallback.EVENT.register((ai, w, tay, e, o) -> e.entityTags().contains(XE) && !ai.getItemInHand(tay).is(Items.LEAD) && !(e instanceof Leashable l && l.getLeashHolder() == ai) ? InteractionResult.FAIL : InteractionResult.PASS);
		k.moiNguoi(10, p -> {
			XeHang.Chuyen c = di.get(p.getUUID());
			if (c == null) return;
			if (!c.xe.isAlive()) { huy(p.getUUID()); Chu.chat(p, "Mất xe hàng rồi. Chuyến này bỏ, bạn không mất gì.", ChatFormatting.RED); return; }
			boolean lac = p.level() != c.w || p.distanceTo(c.xe) > 64;
			c.xaLau = lac ? c.xaLau + 1 : 0;
			if (c.xaLau > 120) { huy(p.getUUID()); Chu.chat(p, "Bạn đi xa quá lâu nên xe hàng quay về. Không mất gì cả.", ChatFormatting.GRAY); }
			if (lac) return;
			c.xe.ejectPassengers(); c.cuop.removeIf(m -> !m.isAlive()); c.cuop.forEach(m -> m.setTarget(c.xe));
			double con = Math.hypot(c.dx + 0.5 - c.xe.getX(), c.dz + 0.5 - c.xe.getZ());
			// đứng xa hay đang gục thì xe chờ, kể cả khi đã sát đích: chưa hộ tống thì chưa có công
			if (p.distanceTo(c.xe) > 12 || Guc.dangGuc(p)) { c.xe.getNavigation().stop(); k.nhanh(p, "Xe đang chờ bạn lại gần.", ChatFormatting.YELLOW); return; }
			if (con <= 4) { huy(p.getUUID()); XeHang.ve(k, p, c, moiBac, tran, tro); return; }
			if (XeHang.denMoc(c.dai - con, c.dai, c.phuc, soPhuc)) { c.phuc++; XeHang.phucKich(k, p, di, c, moiDot); }
			double[] t = XeHang.toiGan(c.xe.getX(), c.xe.getZ(), c.dx + 0.5, c.dz + 0.5, 8);
			BlockPos toi = XeHang.matDuong(c.w, (int) Math.floor(t[0]), (int) Math.floor(t[1]), c.xe.getBlockY());
			if (c.w.getMaxLocalRawBrightness(toi) < sang) { c.xe.getNavigation().stop(); k.nhanh(p, "Đằng trước tối quá, đặt đuốc thì xe mới đi.", ChatFormatting.YELLOW); return; }
			c.xe.getNavigation().moveTo(t[0], toi.getY(), t[1], 1.2);
		});
		// Xe không thuộc chuyến nào nạp lên thì cho đi: sót từ lần đóng server, hay chuyến bỏ lúc xe nằm trong vùng đã ngủ (khi ấy discard không tới được bản
		// đã cất xuống đĩa). Không xét công tắc: tắt cơ chế rồi thì càng không còn ai dọn nó.
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (e instanceof Mob m && m.entityTags().contains(XE)) Nhip2.sau(1, () -> { if (di.values().stream().noneMatch(c -> c.xe == m)) XeHang.choDi(m); });
		});
		Nhip2.moi(200, s -> { if (!k.bat()) List.copyOf(di.keySet()).forEach(this::huy); }); // tắt giữa chừng thì dọn xe
		k.ra(p -> huy(p.getUUID()));
		k.chet(p -> { if (di.containsKey(p.getUUID())) { huy(p.getUUID()); Chu.chat(p, "Bạn ngã xuống nên chuyến hàng bỏ dở. Đi lại lúc nào cũng được.", ChatFormatting.GRAY); } });
		k.dongServer(di::clear);
		k.trang("minecraft:lead", (p, man) -> {
			man.them(Khoi.dong("Con la chở hàng đi khoảng " + dai + " khối, chỉ đi ở chỗ sáng và khi bạn ở gần. Dọc đường có cướp. Xe kẹt thì buộc dây dắt."));
			XeHang.Chuyen c = di.get(p.getUUID());
			if (c != null) { man.them(Khoi.the("Đang hộ tống cho phe " + PHE[c.phe] + ". Đích ở " + c.dx + ", " + c.dz + ".").nut("huy", "Bỏ chuyến")); return; }
			for (int i = 0; i < PHE.length; i++) {
				long n = HoSo.docSo(p, k.khoa("u" + i));
				man.them(Khoi.the("Phe " + PHE[i] + ": " + n + " chuyến trót lọt, hàng bậc " + XeHang.bacUyTin(n, moiBac)).mon(i == 0 ? "minecraft:bow" : i == 1 ? "minecraft:anvil" : "minecraft:book").nut("di:" + i, "Nhận chuyến"));
			}
		}, (p, nut) -> {
			if (Guc.dangGuc(p)) { Chu.chat(p, Guc.CHUA_DUNG, ChatFormatting.RED); return; }
			if (nut.equals("huy")) huy(p.getUUID());
			else if (nut.length() == 4 && nut.startsWith("di:") && nut.charAt(3) >= '0' && nut.charAt(3) - '0' < PHE.length) khoiHanh(k, p, nut.charAt(3) - '0', dai, sang, hoi, toiDa);
			k.moTrang(p);
		});
	}
	private void khoiHanh(KhungCoChe k, ServerPlayer p, int phe, int dai, int sang, int hoi, int toiDa) {
		ServerLevel w = p.level();
		if (di.containsKey(p.getUUID()) || di.size() >= toiDa) { Chu.chat(p, "Các phe đang bận chuyến khác, lát nữa quay lại.", ChatFormatting.GRAY); return; }
		if (w.dimension() != Level.OVERWORLD || !w.canSeeSky(p.blockPosition()) || w.getMaxLocalRawBrightness(p.blockPosition()) < sang) { Chu.chat(p, "Xe chỉ xuất phát ngoài trời ở Thế Giới Thường, chỗ đủ sáng.", ChatFormatting.GRAY); return; }
		if (k.conHoi(p, "di") > 0) { Chu.chat(p, "Phe đang xếp hàng lên xe, đợi " + k.conHoi(p, "di") / 20 + " giây.", ChatFormatting.GRAY); return; }
		int goc = p.getRandom().nextInt(360);
		for (int j = 0; j < 8; j++) {
			int[] d = XeHang.dich(p.getBlockX(), p.getBlockZ(), goc + j * 45, dai);
			if (!w.hasChunk(d[0] >> 4, d[1] >> 4) || !w.getFluidState(XeHang.matDuong(w, d[0], d[1], p.getBlockY()).below()).isEmpty()) continue;
			Mob xe = EntityTypes.MULE.spawn(w, p.blockPosition(), EntitySpawnReason.EVENT);
			if (xe == null) break;
			if (xe instanceof AgeableMob a) a.setAge(0);
			xe.addTag(XE); xe.setCustomName(Component.literal("Xe Hàng Phe " + PHE[phe])); xe.setCustomNameVisible(true);
			XeHang.Chuyen c = new XeHang.Chuyen(); c.xe = xe; c.w = w; c.phe = phe; c.dx = d[0]; c.dz = d[1]; c.dai = dai;
			di.put(p.getUUID(), c); k.hoi(p, "di", hoi);
			Chu.chat(p, "Xe hàng đã lên đường tới " + d[0] + ", " + d[1] + ". Đi cạnh nó và giữ nó sống.", ChatFormatting.GOLD);
			return;
		}
		Chu.chat(p, "Quanh đây không có đường cho xe đi.", ChatFormatting.GRAY);
	}
	private void huy(UUID u) {
		XeHang.Chuyen c = di.remove(u);
		if (c == null) return;
		XeHang.choDi(c.xe);
		c.cuop.forEach(Mob::discard);
	}

	/** Chuyến hàng đang đi: phục kích, trả công và phần tính đường. */
	static final class XeHang {
		private XeHang() {}
		static final class Chuyen {
			Mob xe; ServerLevel w; int phe, dx, dz, phuc, xaLau; double dai;
			final List<Mob> cuop = new ArrayList<>();
		}
		/** Cho xe đi: trả lại dây dắt nếu đang buộc. */
		static void choDi(Mob xe) {
			if (xe.isLeashed()) xe.dropLeash();
			xe.discard();
		}
		/** Báo trước bằng chuông và khói, hai giây sau cướp mới xuất hiện ở đúng chỗ đó. */
		static void phucKich(KhungCoChe k, ServerPlayer p, Map<UUID, Chuyen> di, Chuyen c, int so) {
			BlockPos b = choPhuc(c.w, c.xe.blockPosition(), p.getRandom().nextInt(360));
			if (b == null) return; // quanh xe là vực: cướp ra dưới đáy vực thì không bao giờ tới được xe
			c.w.playSound(null, b, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 2, 0.6f);
			c.w.sendParticles(ParticleTypes.LARGE_SMOKE, b.getX() + 0.5, b.getY() + 1, b.getZ() + 0.5, 40, 0.6, 1, 0.6, 0.02);
			Chu.chat(p, "Cướp đường sắp nhảy ra từ chỗ khói. Chặn chúng trước khi tới xe!", ChatFormatting.RED);
			k.sau(40, () -> {
				if (di.get(p.getUUID()) != c) return;
				for (int i = 0; i < so && SuatQuai.con(p.getUUID()) > 0; i++) {
					Mob m = EntityTypes.HUSK.spawn(c.w, b, EntitySpawnReason.EVENT);
					if (m == null) continue;
					m.addTag("dq2.tran.xehang"); // cướp của chuyến này: hệ khác đừng đặt tên, giữ lại hay treo thưởng
					SuatQuai.nhan(p.getUUID(), m); m.setTarget(c.xe); c.cuop.add(m);
				}
			});
		}
		static void ve(KhungCoChe k, ServerPlayer p, Chuyen c, int moiBac, int tran, int tro) {
			int bac = bacUyTin(HoSo.congSo(p, k.khoa("u" + c.phe), 1), moiBac);
			if (k.tranGio(p, "ve", 1, tran) == 0) { Chu.chat(p, "Xe tới nơi, uy tín vẫn được ghi. Giờ chơi này bạn đã nhận đủ hàng phe.", ChatFormatting.GRAY); return; }
			Chu.chat(p, "Xe tới nơi an toàn. Phe " + CcHoTongXeHangCuaPhe.PHE[c.phe] + " trả công bằng hàng của họ.", ChatFormatting.GREEN);
			k.qua(p, "nl:tro_canh", tro + 2 * bac);
			if (c.phe == 0) { k.qua(p, "minecraft:arrow", 16 + 8 * bac); k.qua(p, "minecraft:cooked_beef", 4 + bac); }
			else if (c.phe == 1) k.qua(p, "minecraft:iron_ingot", 4 + 2 * bac);
			else { k.qua(p, "minecraft:lapis_lazuli", 8 + 4 * bac); k.qua(p, "minecraft:experience_bottle", 2 + bac); }
		}
		static BlockPos mat(ServerLevel w, int x, int z) { return new BlockPos(x, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z); }
		/** Chỗ cướp ra: cách xe 9 khối, ngang tầm xe; thử tám hướng từ góc goc, không hướng nào có đất thì null. */
		private static @Nullable BlockPos choPhuc(ServerLevel w, BlockPos xe, int goc) {
			for (int j = 0; j < 8; j++) {
				int[] d = dich(xe.getX(), xe.getZ(), goc + j * 45, 9);
				BlockPos b = matGan(w, d[0], d[1], xe.getY());
				if (b != null) return b;
			}
			return null;
		}
		/** Như matGan, nhưng quanh tầm xe không có đất thì lấy mặt cao nhất của cột. */
		static BlockPos matDuong(ServerLevel w, int x, int z, int y) {
			BlockPos b = matGan(w, x, z, y);
			return b != null ? b : mat(w, x, z);
		}
		/**
		 * Mặt đất ở cột (x, z) gần tầm y. Mặt cao nhất của cột cách y quá LECH khối thì đó là công trình bắc ngang trên đầu (trần xây tới y 1023) hoặc
		 * đáy vực, không phải đường xe đi: dò mặt đất từ y trong LECH khối, null khi không có. Mặt nước cũng tính là mặt, như mặt cột.
		 */
		static @Nullable BlockPos matGan(ServerLevel w, int x, int z, int y) {
			BlockPos m = mat(w, x, z);
			if (Math.abs(m.getY() - y) <= LECH || !w.hasChunk(x >> 4, z >> 4)) return m;
			int cao = matTu(y, LECH, i -> trong(w, new BlockPos(x, i, z)), i -> dac(w, new BlockPos(x, i, z)) || !w.getFluidState(new BlockPos(x, i, z)).isEmpty());
			return cao == Integer.MIN_VALUE ? null : new BlockPos(x, cao, z);
		}
		/** Đủ chỗ cho chân và đầu, không ngập. */
		private static boolean trong(ServerLevel w, BlockPos o) { return !dac(w, o) && !dac(w, o.above()) && w.getFluidState(o).isEmpty(); }
		private static boolean dac(ServerLevel w, BlockPos o) { return !w.getBlockState(o).getCollisionShape(w, o).isEmpty(); }
		// ---------- phần thuần ----------
		static final int LECH = 24;
		/**
		 * Mặt đất nối với tầm y: y đang trống thì dò xuống, y nằm trong đất thì dò lên (nên không chui vào hang dưới sườn đồi); hướng ấy không có thì dò
		 * hướng kia. trong(i): đứng lọt ở độ cao i; nen(i): ô i đỡ được chân. Lệch tối đa lech khối, không có thì Integer.MIN_VALUE.
		 */
		static int matTu(int y, int lech, IntPredicate trong, IntPredicate nen) {
			int truoc = trong.test(y) ? -1 : 1;
			for (int huong : new int[] {truoc, -truoc}) for (int i = 0; i <= lech; i++) {
				int cao = y + huong * i;
				if (trong.test(cao) && nen.test(cao - 1)) return cao;
			}
			return Integer.MIN_VALUE;
		}
		static int[] dich(int x, int z, int goc, int dai) { double a = Math.toRadians(goc); return new int[] {x + (int) Math.round(Math.cos(a) * dai), z + (int) Math.round(Math.sin(a) * dai)}; }
		/** Điểm cách xe tối đa buoc khối trên đường thẳng tới đích, để la tìm được đường. */
		static double[] toiGan(double x, double z, double dx, double dz, double buoc) {
			double d = Math.hypot(dx - x, dz - z), t = d <= buoc ? 1 : buoc / d;
			return new double[] {x + (dx - x) * t, z + (dz - z) * t};
		}
		/** Phục kích thứ da + 1 đến khi xe đi được (da + 1) / (so + 1) quãng đường. */
		static boolean denMoc(double daDi, double tong, int da, int so) { return da < so && daDi >= tong * (da + 1) / (so + 1); }
		static int bacUyTin(long chuyen, int moiBac) { return (int) Math.min(3, chuyen / Math.max(1, moiBac)); }
	}
}
