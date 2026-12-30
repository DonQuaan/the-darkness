package dqboss;

import dq2nen.Chu;
import dq2nen.KhoiTam;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Cuồng phong: gió quét cả sân theo một hướng. Cứ mỗi nhịp, ai đứng trơ ra thì bị thổi lùi và mất máu. Núp sau vật chắn (phía khuất gió) thì yên,
 * ngồi thấp thì chỉ bị xô nhẹ. Chỗ nào không có vật để núp thì lúc báo dựng hai bức vách tạm.
 */
final class MdCuongPhong implements MoDun {
	static final int NHIP = 10;
	/** Vật chắn phải nằm trong bấy nhiêu khối về phía gió tới, ngang ngực. */
	static final double TAM = 3;
	static final double NGUC = 1.2;
	/** Người vào sân giữa chừng được bấy nhiêu tick nhìn gió rồi mới bị tính. */
	static final int KIP_NHIN = 24;

	/** day: tốc độ bị thổi (khối mỗi tick); phan: phần sát thương của chiêu. */
	record Don(double day, double phan) {}

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int lau = l.p.nguyen("lau");
		double luc = l.p.so("luc");
		int bao = Mau.bao(t, l.bao);
		int huong = t.rnd.nextInt(4);
		int gx = huong == 0 ? 1 : huong == 1 ? -1 : 0, gz = huong == 2 ? 1 : huong == 3 ? -1 : 0;
		Map<UUID, Integer> thayTu = new HashMap<>();
		List<BlockPos> vach = new ArrayList<>();
		List<Entity> dai = new ArrayList<>();
		// chủ riêng của lượt này: luật sân đổi giữa trận thì trả mọi khối mang mã trận, vách trú không được mất theo
		UUID chu = UUID.randomUUID();
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				int k = i - bao;
				if (k >= lau) {
					dut();
					return false;
				}
				for (ServerPlayer p : t.gan) thayTu.putIfAbsent(p.getUUID(), i);
				if (i == 0) moDau(t, l, gx, gz, bao, lau, chu, vach, dai);
				if (i % 3 == 0) gio(t, gx, gz, k < 0 ? 0.4 : 1.1);
				if (k < 0) {
					if (i % 5 == 0) for (ServerPlayer p : t.gan) muiTen(t, l.rgb, p.position(), gx, gz);
					if (i % 8 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.ENDER_DRAGON_FLAP, 3, 0.6 + 0.8 * i / bao);
					return true;
				}
				if (k == 0) t.vungTay();
				if (!nhip(k, lau)) return true;
				Ve.am(t.w, t.boss.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST, 3, 0.6);
				for (ServerPlayer p : List.copyOf(t.gan)) {
					if (!t.trongTran(p) || i - thayTu.getOrDefault(p.getUUID(), i) < KIP_NHIN) continue;
					boolean ngoi = p.isShiftKeyDown();
					Don d = don(che(t, p, p.position(), gx, gz), ngoi, luc);
					if (d.phan() <= 0) Chu.nhanh(p, d.day() > 0 ? "Bạn bám được đất, gió chỉ xô nhẹ." : "Vật chắn đỡ hết gió cho bạn.", ChatFormatting.GREEN);
					if (d.day() <= 0) continue;
					if (d.phan() > 0) {
						Ve.hat(t.w, ParticleTypes.GUST, p.position().add(0, 0.8, 0), 2, 0.4, 0);
						Chu.nhanh(p, "Gió quật trúng bạn! Núp sau vật hoặc ngồi thấp xuống.", ChatFormatting.RED);
						l.trung(t, p, d.phan()); // trước lúc đẩy: đòn kèm cú hất riêng, hướng gió phải đè lên sau
					}
					Tran.day(p, new Vec3(gx * d.day(), dayDoc(ngoi, p.onGround(), p.getKnownMovement().y), gz * d.day()));
				}
				return true;
			}

			@Override
			public void dut() {
				vach.forEach(o -> KhoiTam.go(t.w, o));
				vach.clear();
				dai.forEach(t::boVat);
				dai.clear();
			}
		};
	}

	/** Lúc bắt đầu báo: nói rõ hướng gió, kẻ dải theo gió, và dựng vách nếu có người không có gì để núp. */
	private static void moDau(Tran t, LuotChieu l, int gx, int gz, int bao, int lau, UUID chu, List<BlockPos> vach, List<Entity> dai) {
		String loi = "Gió lớn thổi về phía " + tenHuong(gx, gz) + "! Núp sau vật chắn hoặc ngồi thấp.";
		for (ServerPlayer p : t.gan) Chu.nhanh(p, loi, ChatFormatting.AQUA);
		double r = Math.min(t.banKinh(), 18);
		for (int lech = -6; lech <= 6; lech += 6) {
			Vec3 a = t.nha.add(-gx * r - gz * lech, 0, -gz * r + gx * lech);
			dai.add(t.vatBao(Ve.dai(t.w, a, Ve.yaw(new Vec3(gx, 0, gz)), r * 2, 0.6, l.rgb), bao + 4));
		}
		List<ServerPlayer> ho = new ArrayList<>();
		for (ServerPlayer p : t.gan) if (!coChoNup(t, p, gx, gz)) ho.add(p);
		if (ho.isEmpty()) return;
		// hai vách: một mình thì hai bên người đó, đông thì chia cho hai người đang trơ trọi
		for (int i = 0; i < 2; i++) dungVach(t, ho.get(i % ho.size()), gx, gz, i == 0 ? 1 : -1, bao + lau + NHIP, chu, vach);
	}

	private static boolean coChoNup(Tran t, ServerPlayer p, int gx, int gz) {
		if (che(t, p, p.position(), gx, gz)) return true;
		for (double r = 1.5; r <= 4.5; r += 1.5) for (int g = 0; g < 8; g++) {
			double goc = Math.PI / 4 * g;
			Vec3 c = Ve.tren(t.w, p.position().add(Math.cos(goc) * r, 0, Math.sin(goc) * r));
			if (Math.abs(c.y - p.getY()) < 1.5 && Ve.dungDuoc(t.w, c) && che(t, p, c, gx, gz)) return true;
		}
		return false;
	}

	private static boolean che(Tran t, ServerPlayer p, Vec3 chan, int gx, int gz) {
		Vec3 nguc = chan.add(0, NGUC, 0), dau = dauTia(nguc, gx, gz);
		return Ve.nap(t.w, dau.x, dau.z) && t.w.clip(new ClipContext(nguc, dau, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS;
	}

	private static void dungVach(Tran t, ServerPlayer moc, int gx, int gz, int ben, int song, UUID chu, List<BlockPos> vach) {
		for (int[] c : choVach(gx, gz, ben)) {
			double x = moc.getBlockX() + c[0] + 0.5, z = moc.getBlockZ() + c[1] + 0.5;
			double san = Ve.san(t.w, x, moc.getY(), z);
			if (Math.abs(san - moc.getY()) > 1.5) continue;
			BlockPos goc = BlockPos.containing(x, san + 0.01, z);
			List<BlockPos> o = oVach(gx, gz).stream().map(d -> goc.offset(d[0], d[1], d[2])).toList();
			if (!o.stream().allMatch(b -> trong(t, b, b.getY() == goc.getY()))) continue;
			for (BlockPos b : o) if (KhoiTam.dat(t.w, b, Blocks.COBBLESTONE.defaultBlockState(), song, chu)) vach.add(b);
			Ve.vo(t.w, Vec3.atCenterOf(goc), Blocks.COBBLESTONE, 2, 0.7);
			return;
		}
	}

	/** Ô đặt vách được: trống, không đè lên sinh vật nào (kể cả người đang gục, thú nuôi), và hàng dưới cùng phải có nền đỡ. */
	private static boolean trong(Tran t, BlockPos o, boolean day) {
		if (!Ve.nap(t.w, o.getX(), o.getZ()) || !t.w.getBlockState(o).canBeReplaced() || !t.w.getFluidState(o).isEmpty()) return false;
		if (day && !Ve.ran(t.w, o.getX() + 0.5, o.getY() - 0.5, o.getZ() + 0.5)) return false;
		return t.w.getEntitiesOfClass(LivingEntity.class, new AABB(o).inflate(0.2)).isEmpty();
	}

	/** Hạt mây bay ngang khắp sân và ngay trước mặt từng người, cùng một chiều. */
	private static void gio(Tran t, int gx, int gz, double toc) {
		double r = Math.min(t.banKinh(), 18);
		for (int i = 0; i < 12; i++) hatBay(t, Mau.quanh(t, t.nha, 0, r).add(0, 0.4 + t.rnd.nextDouble() * 2, 0), gx, gz, toc);
		for (ServerPlayer p : t.gan) for (int i = -1; i <= 1; i++) hatBay(t, p.position().add(-gx * 4 - gz * i * 1.5, 1 + 0.4 * i, -gz * 4 + gx * i * 1.5), gx, gz, toc);
	}

	private static void hatBay(Tran t, Vec3 a, int gx, int gz, double toc) {
		t.w.sendParticles(ParticleTypes.CLOUD, true, true, a.x, a.y, a.z, 0, gx, 0, gz, toc);
	}

	/** Mũi tên dưới chân chỉ chiều gió thổi tới đâu. */
	private static void muiTen(Tran t, int rgb, Vec3 chan, int gx, int gz) {
		Vec3 g = new Vec3(gx, 0, gz), n = new Vec3(-gz, 0, gx);
		Vec3 ngon = chan.add(g.scale(2)).add(0, 0.15, 0);
		Ve.duong(t.w, Ve.bui(rgb, 1.2), chan.subtract(g.scale(1.5)).add(0, 0.15, 0), ngon, 0.5);
		for (int ben = -1; ben <= 1; ben += 2) Ve.duong(t.w, Ve.bui(rgb, 1.2), ngon, ngon.subtract(g.scale(0.8)).add(n.scale(0.8 * ben)), 0.4);
	}

	// ---------- Phần tính thuần ----------
	/** Điểm cuối của tia dò vật chắn: từ ngực đi ngược chiều gió. */
	static Vec3 dauTia(Vec3 nguc, int gx, int gz) {
		return nguc.add(-gx * TAM, 0, -gz * TAM);
	}

	/** k: số tick từ lúc gió nổi. */
	static boolean nhip(int k, int lau) {
		return k >= 0 && k < lau && k % NHIP == 0;
	}

	static Don don(boolean che, boolean ngoi, double luc) {
		if (che) return new Don(0, 0);
		return ngoi ? new Don(luc * 0.3, 0) : new Don(luc, 0.2);
	}

	/** Vận tốc dọc khi bị thổi: đang đứng thì hất nhẹ cho trôi; đang ngồi thì giữ sát đất (nhấc lên là mất phanh mép vực); đang rơi thì rơi tiếp. */
	static double dayDoc(boolean ngoi, boolean chamDat, double vanTocDoc) {
		if (!chamDat) return Math.min(0, vanTocDoc);
		return ngoi ? 0 : 0.1;
	}

	/** Sáu ô của một bức vách (rộng 3, cao 2) quay mặt đón gió, tính từ ô giữa dưới cùng. */
	static List<int[]> oVach(int gx, int gz) {
		List<int[]> ra = new ArrayList<>();
		for (int i = -1; i <= 1; i++) for (int y = 0; y < 2; y++) ra.add(new int[] {-gz * i, y, gx * i});
		return ra;
	}

	/** Các chỗ thử dựng vách (dx, dz) so với người, lệch sang một bên; chỗ gần thử trước để kịp chạy tới. */
	static List<int[]> choVach(int gx, int gz, int ben) {
		List<int[]> ra = new ArrayList<>();
		for (int ngang = 3; ngang <= 4; ngang++) for (int doc : new int[] {-1, 0, 1}) ra.add(new int[] {-gz * ngang * ben + gx * doc, gx * ngang * ben + gz * doc});
		return ra;
	}

	static String tenHuong(int gx, int gz) {
		return gx > 0 ? "đông" : gx < 0 ? "tây" : gz > 0 ? "nam" : "bắc";
	}
}
