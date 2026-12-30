package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.Kho2;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SuatQuai;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Mạch quặng sống: đang đào đá sâu thỉnh thoảng lộ một mạch giàu có giờ; đào quanh đó được thêm quặng nhưng tiếng cuốc gọi quái tới giữ. */
public final class CcMachQuangSong implements CoChe {
	private static final class Mach {
		final ServerLevel w;
		final BlockPos o;
		final int het;
		final UUID tran = UUID.randomUUID();
		int cuoc, dot;

		Mach(ServerLevel w, BlockPos o, int het) {
			this.w = w;
			this.o = o;
			this.het = het;
		}
	}

	/** Số tick từ lúc khói báo chỗ tới lúc quái chui ra. */
	private static final int BAO_TRUOC = 30;
	private static final int[][] HUONG = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

	private final Map<UUID, Mach> dang = new HashMap<>();

	@Override
	public void mo(KhungCoChe k) {
		int chac = k.nguyen("chac", 300), nghi = k.nguyen("nghi", 12000), song = k.nguyen("song", 2400), moi = Math.max(1, k.nguyen("cuoc_moi_dot", 8));
		int soDot = k.nguyen("so_dot", 3), quai = k.nguyen("quai_moi_dot", 3), tran = k.nguyen("tran", 24);
		double tiLe = k.so("ti_le", 0.004), tiLeQuang = k.so("ti_le_quang", 0.35), r = k.so("ban_kinh", 8);
		k.dongServer(dang::clear);
		k.ra(p -> dang.remove(p.getUUID()));
		k.phaKhoi((p, o, cu) -> {
			ServerLevel w = p.level();
			boolean nether = w.dimension() == Level.NETHER;
			if (p.isCreative() || !p.hasCorrectToolForDrops(cu) || !cu.is(BlockTags.BASE_STONE_OVERWORLD) && !cu.is(BlockTags.BASE_STONE_NETHER)) return;
			Mach m = dang.values().stream().filter(x -> x.w == w && x.het > Nhip2.tick() && x.o.distSqr(o) <= r * r).findFirst().orElse(null);
			if (m != null) {
				if (p.getRandom().nextDouble() < tiLeQuang && k.tranGio(p, "quang", 1, tran) > 0) k.qua(p, quang(p.getRandom().nextDouble(), nether), 1);
				if (coDot(++m.cuoc, moi, m.dot, soDot) && goiQuai(k, p, m, quai)) m.dot++;
				return;
			}
			if (dang.containsKey(p.getUUID()) || !nether && (w.dimension() != Level.OVERWORLD || o.getY() > 48) || k.conHoi(p, "lo") > 0) return;
			String kh = Mon2.khoa(k.khoa("truot"));
			long truot = HoSo.docSo(p, kh);
			if (!Mon2.trung(p.getRandom().nextDouble(), tiLe, truot, chac)) {
				HoSo.ghiSo(p, kh, truot + 1);
				return;
			}
			HoSo.ghiSo(p, kh, 0);
			HoSo.congSo(p, k.khoa("so"), 1);
			k.hoi(p, "lo", nghi);
			dang.put(p.getUUID(), new Mach(w, o.immutable(), Nhip2.tick() + song));
			w.playSound(null, o, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2, 0.6f);
			k.nhanh(p, "Mạch quặng sống lộ ra! Đào đá quanh đây trong " + song / 20 + " giây, coi chừng quái nghe tiếng.", ChatFormatting.GOLD);
		});
		k.moiNhip(20, s -> dang.entrySet().removeIf(e -> {
			Mach m = e.getValue();
			if (m.het > Nhip2.tick()) {
				m.w.sendParticles(ParticleTypes.WAX_ON, m.o.getX() + 0.5, m.o.getY() + 0.5, m.o.getZ() + 0.5, 20, r / 3, 1, r / 3, 0);
				return false;
			}
			ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
			if (p != null) k.nhanh(p, "Mạch quặng sống đã lặng.", ChatFormatting.GRAY);
			return true;
		}));
		k.trang("minecraft:raw_gold", (p, man) -> {
			man.them(Khoi.dong("Đào đá sâu (từ độ cao 48 trở xuống) hoặc đá ở Hoả Ngục, thỉnh thoảng lộ một mạch giàu. Đào đá trong " + Math.round(r) + " khối quanh đó để lấy quặng."))
				.them(Khoi.dong("Cứ " + moi + " nhát cuốc là một đợt quái kéo tới, tối đa " + soDot + " đợt. Chuẩn bị gươm và đèn, rủ bạn giữ lưng."))
				.them(Khoi.dong("Số mạch bạn đã tìm thấy: " + HoSo.docSo(p, k.khoa("so"))).mau("gold"));
			Mach m = dang.get(p.getUUID());
			if (m != null && m.het > Nhip2.tick()) man.them(Khoi.the("Mạch đang lộ tại " + m.o.getX() + ", " + m.o.getY() + ", " + m.o.getZ() + ", còn " + (m.het - Nhip2.tick()) / 20 + " giây.").mau("green"));
		}, (p, nut) -> {});
	}

	/** Khói và chuông báo chỗ trước, BAO_TRUOC tick sau mới thả. false khi quanh người đào không có chỗ đứng nào: chưa tính đợt. */
	private static boolean goiQuai(KhungCoChe k, ServerPlayer p, Mach m, int so) {
		BlockPos goc = p.blockPosition();
		// chỉ lấy chỗ thông với người đào, để quái không chui ra trong hốc kín sau vách
		List<BlockPos> cho = new ArrayList<>(toi(5, 2, x -> thong(m.w, goc.offset(x[0], x[1], x[2]))).stream()
			.map(x -> goc.offset(x[0], x[1], x[2])).filter(b -> b.distSqr(goc) >= 9 && dungDuoc(m.w, b)).toList());
		if (cho.isEmpty()) return false;
		List<BlockPos> chon = new ArrayList<>();
		while (chon.size() < so && !cho.isEmpty()) chon.add(cho.remove(p.getRandom().nextInt(cho.size())));
		for (BlockPos b : chon) m.w.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, b.getX() + 0.5, b.getY() + 0.8, b.getZ() + 0.5, 25, 0.25, 0.6, 0.25, 0.01);
		m.w.playSound(null, m.o, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 2, 0.5f);
		Chu.nhanh(p, "Tiếng cuốc vang xa: quái sắp chui ra chỗ lửa xanh, thủ thế!", ChatFormatting.RED);
		k.sau(BAO_TRUOC, () -> tha(p, m, chon));
		return true;
	}

	/** Thả một đợt: loài 2.0 thù địch của vùng nếu hệ quái đang bật, không thì quái thường. */
	private static void tha(ServerPlayer p, Mach m, List<BlockPos> chon) {
		if (p.isRemoved() || p.level() != m.w) return;
		String vung = Vung.cua(m.w, m.o);
		List<String> loai = Kho2.tatCa("quai").entrySet().stream().filter(e -> Json2.chu(e.getValue(), "vung", "").equals(vung)
			&& Json2.chu(e.getValue(), "loai", "thu_dich").equals("thu_dich") && giuMach(Json2.chu(e.getValue(), "than", ""))).map(Map.Entry::getKey).toList();
		boolean nether = m.w.dimension() == Level.NETHER;
		for (BlockPos b : chon) {
			if (SuatQuai.con(m.tran) <= 0 || !dungDuoc(m.w, b)) continue;
			Mob q = loai.isEmpty() ? null : Noi.quai.goi(loai.get(p.getRandom().nextInt(loai.size())), m.w, Vec3.atBottomCenterOf(b), m.tran);
			if (q == null) {
				EntityType<? extends Mob> t = nether ? EntityTypes.WITHER_SKELETON : p.getRandom().nextBoolean() ? EntityTypes.ZOMBIE : EntityTypes.SKELETON;
				// xương khô Hoả Ngục cao hơn hai khối: hầm thấp thì thả xương thường
				if (nether && !m.w.noCollision(t.getSpawnAABB(b.getX() + 0.5, b.getY(), b.getZ() + 0.5))) t = EntityTypes.SKELETON;
				q = t.spawn(m.w, b, EntitySpawnReason.EVENT);
				if (q != null) SuatQuai.nhan(m.tran, q);
			}
			if (q != null) q.setTarget(p);
		}
	}

	private static boolean thong(ServerLevel w, BlockPos b) {
		return w.getBlockState(b).getCollisionShape(w, b).isEmpty() && w.getFluidState(b).isEmpty();
	}

	private static boolean dungDuoc(ServerLevel w, BlockPos b) {
		return thong(w, b) && thong(w, b.above()) && !w.getBlockState(b.below()).getCollisionShape(w, b.below()).isEmpty();
	}

	/** Các ô lệch thông liền với ô gốc (0,0,0) trong hộp ngang ban, cao cao; thong hỏi một ô có đi qua được không. */
	static List<int[]> toi(int ban, int cao, Predicate<int[]> thong) {
		boolean[][][] thay = new boolean[ban * 2 + 1][cao * 2 + 1][ban * 2 + 1];
		thay[ban][cao][ban] = true;
		List<int[]> ra = new ArrayList<>();
		ra.add(new int[3]);
		for (int i = 0; i < ra.size(); i++)
			for (int[] h : HUONG) {
				int x = ra.get(i)[0] + h[0], y = ra.get(i)[1] + h[1], z = ra.get(i)[2] + h[2];
				if (Math.abs(x) > ban || Math.abs(y) > cao || Math.abs(z) > ban || thay[x + ban][y + cao][z + ban]) continue;
				thay[x + ban][y + cao][z + ban] = true;
				int[] o = {x, y, z};
				if (thong.test(o)) ra.add(o);
			}
		return ra;
	}

	/** Thân đi bộ, biết đánh, đủ nhỏ cho đường hầm. */
	static boolean giuMach(String than) {
		return List.of("zombie", "husk", "skeleton", "stray", "bogged", "spider", "cave_spider", "silverfish", "zombie_villager", "wither_skeleton").contains(than);
	}

	/** Đúng nhát cuốc thứ moi, 2 moi... và còn đợt. */
	static boolean coDot(int cuoc, int moi, int daDot, int toiDa) {
		return daDot < toiDa && cuoc % moi == 0;
	}

	/** Quặng thêm của một nhát cuốc trong mạch: kim cương hiếm nhất. */
	static String quang(double rut, boolean nether) {
		if (nether) return rut < 0.6 ? "minecraft:quartz" : rut < 0.85 ? "minecraft:glowstone_dust" : "minecraft:gold_nugget";
		return rut < 0.4 ? "minecraft:coal" : rut < 0.72 ? "minecraft:raw_iron" : rut < 0.87 ? "minecraft:raw_gold" : rut < 0.96 ? "minecraft:lapis_lazuli" : "minecraft:diamond";
	}
}
