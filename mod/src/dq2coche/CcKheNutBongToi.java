package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.SuatQuai;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;

/** Khe nứt bóng tối (CC-100): khe mở gần một người đang chơi, diệt hết đợt quái trước hạn thì khe đóng, để lâu thì lan. */
public final class CcKheNutBongToi implements CoChe {
	private static final class Khe {
		BlockPos o;
		int muc = 1, han, vang, no; // no: số con biến mất chưa chết, còn phải thả bù
		final UUID tran = UUID.randomUUID();
		final List<Mob> quai = new ArrayList<>();
		final Set<UUID> gop = new HashSet<>();
	}

	private Khe khe;
	private int doi;
	/** Chỗ khe đang mở ở thế giới thường, null khi không có; quán rượu (CC-188) đọc để kể tin. */
	static BlockPos dangMo;

	/**
	 * Quanh chỗ này đang có trận boss (boss dữ liệu hay boss 1.5), raid ở nhà hay ở đấu trường thì các cơ chế thả quái ở Thế giới thường đứng lại,
	 * không ném thêm quái vào sân. Chỉ đọc sổ trận trong bộ nhớ. Bài thử ngoài game thay hàm hỏi.
	 */
	static BiPredicate<ServerLevel, BlockPos> coTran = dqraid.RaidApi::coTranGan;

	@Override
	public void mo(KhungCoChe k) {
		int cach = k.nguyen("cach_tick", 36000), lan = k.nguyen("lan_tick", 2400), goc = k.nguyen("quai_goc", 4), tran = k.nguyen("tran_gio", 9);
		String soDong = Mon2.khoa(k.khoa("dong"));
		k.moiNhip(20, s -> {
			if (khe != null) nhip(k, s, lan, tran, soDong);
			else if (!s.overworld().players().isEmpty() && (doi += 20) >= cach) doi = moKhe(s.overworld(), lan, goc) ? 0 : cach - 600;
		});
		k.haQuai((p, e, nguon) -> {
			if (khe != null && khe.quai.removeIf(m -> m.getUUID().equals(e.getUUID()))) khe.gop.add(p.getUUID());
		});
		k.ra(p -> { if (khe != null) khe.gop.remove(p.getUUID()); });
		k.dongServer(() -> { khe = null; dangMo = null; doi = 0; });
		Nhip2.moi(100, s -> { if (khe != null && (!k.bat() || s.overworld().getDifficulty() == Difficulty.PEACEFUL)) dong(s.overworld()); });
		k.trang("minecraft:crying_obsidian", (p, man) -> {
			if (khe == null) man.them(Khoi.dong("Chưa có khe nứt nào. Khi khe mở, chuông sẽ báo kèm hướng đi.").mau("gray"));
			else {
				man.them(Khoi.dong("Khe nứt cách " + TroKheNut.xa(p, khe.o) + ", còn " + (khe.quai.size() + khe.no) + " con, lan tới mức " + khe.muc + "/3.").mau("light_purple"));
				man.them(Khoi.thanh("Thời gian trước khi lan", (khe.han - Nhip2.tick()) / (double) lan));
			}
			man.them(Khoi.dong("Bạn đã góp đóng " + HoSo.docSo(p, soDong) + " khe. Đóng càng sớm càng nhiều Đồng Ấn; mỗi khe thứ 5 cho thêm Than Hồn."));
		}, (p, nut) -> {});
	}

	private boolean moKhe(ServerLevel w, int lan, int goc) {
		List<ServerPlayer> ds = w.players().stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
		if (ds.isEmpty() || w.getDifficulty() == Difficulty.PEACEFUL) return false;
		var r = w.getRandom();
		ServerPlayer p = ds.get(r.nextInt(ds.size()));
		double goc2 = r.nextDouble() * Math.PI * 2, xaKhe = 16 + r.nextInt(12);
		BlockPos cho = TroThaQuai.choDung(w, p.blockPosition(), p.getBlockX() + (int) (Math.cos(goc2) * xaKhe), p.getBlockZ() + (int) (Math.sin(goc2) * xaKhe));
		if (cho == null || coTran.test(w, cho)) return false; // trả false thì tự hẹn lại
		Khe h = new Khe();
		h.o = cho; h.han = Nhip2.tick() + lan;
		for (int i = 0; i < TroKheNut.soQuai(1, goc); i++) TroThaQuai.tha(w, i % 2 == 0 ? EntityTypes.HUSK : EntityTypes.SPIDER, cho, 3, 0, "dq2.cc.khenut", "Quái Khe Nứt", h.tran, h.quai);
		if (h.quai.isEmpty()) return false;
		khe = h;
		dangMo = cho;
		for (ServerPlayer x : ds) if (x.blockPosition().closerThan(cho, 96)) {
			Chu.chat(x, "Một khe nứt bóng tối vừa mở, cách bạn " + TroKheNut.xa(x, cho) + ". Diệt hết quái trong " + lan / 1200 + " phút kẻo nó lan.", ChatFormatting.LIGHT_PURPLE);
			w.playSound(null, x.getX(), x.getY(), x.getZ(), SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 1f, 0.6f);
		}
		return true;
	}

	private void nhip(KhungCoChe k, MinecraftServer s, int lan, int tran, String soDong) {
		ServerLevel w = s.overworld();
		Khe h = khe;
		List<ServerPlayer> gan = w.players().stream().filter(p -> !p.isSpectator() && p.blockPosition().closerThan(h.o, 64)).toList();
		if (gan.isEmpty()) {
			h.han += 20; // không ai ở gần thì khe không lan
			if ((h.vang += 20) >= 1200) dong(w);
			return;
		}
		h.vang = 0;
		w.sendParticles(ParticleTypes.REVERSE_PORTAL, h.o.getX() + 0.5, h.o.getY() + 1.2, h.o.getZ() + 0.5, 40, 0.3, 1.0, 0.3, 0.02);
		h.no += TroThaQuai.quet(w, h.quai);
		boolean danh = coTran.test(w, h.o);
		if (danh) h.han += 20; // trận mở cạnh khe đang mở: khe đứng yên, hết trận mới thả bù và lan tiếp
		while (!danh && h.no > 0 && TroThaQuai.tha(w, EntityTypes.HUSK, h.o, 3, 0, "dq2.cc.khenut", "Quái Khe Nứt", h.tran, h.quai)) h.no--;
		if (h.quai.isEmpty() && h.no == 0) {
			TroKheNut.khep(k, s, h.gop, gan, h.muc, tran, soDong);
			dong(w);
		} else if (!danh && Nhip2.tick() >= h.han) {
			String chu = h.muc >= 3 ? "Khe nứt đã cạn sức và tự khép lại." : "Khe nứt lan rộng, thêm quái tràn ra!";
			for (ServerPlayer p : gan) Chu.chat(p, chu, ChatFormatting.DARK_PURPLE);
			if (h.muc >= 3) dong(w);
			else {
				h.muc++;
				h.han = Nhip2.tick() + lan;
				for (int i = 0; i < 2; i++) TroThaQuai.tha(w, EntityTypes.HUSK, h.o, 3, 0, "dq2.cc.khenut", "Quái Khe Nứt", h.tran, h.quai);
			}
		}
	}

	private void dong(ServerLevel w) {
		for (Mob m : khe.quai) if (w.getEntity(m.getUUID()) instanceof Mob x) x.discard();
		khe = null;
		dangMo = null;
		doi = 0;
	}
}

/** Trả công, chỉ đường và phần tính thuần của khe nứt. */
final class TroKheNut {
	private TroKheNut() {}

	/** Khe đóng: trả công người đã góp; không ai góp (quái chết vì ngã, lửa...) thì vẫn báo cho người ở gần biết khe đã hết. */
	static void khep(KhungCoChe k, MinecraftServer s, Set<UUID> gop, List<ServerPlayer> gan, int muc, int tran, String soDong) {
		for (UUID id : gop) if (s.getPlayerList().getPlayer(id) instanceof ServerPlayer p) thuong(k, p, muc, tran, soDong);
		if (gop.isEmpty()) for (ServerPlayer p : gan) Chu.chat(p, "Khe nứt đã khép. Tự tay hạ quái khe nứt mới được chia Đồng Ấn.", ChatFormatting.GRAY);
	}

	private static void thuong(KhungCoChe k, ServerPlayer p, int muc, int tran, String soDong) {
		int so = k.tranGio(p, "dong_an", thuongTheoMuc(muc), tran);
		long nhan = so > 0 ? NguyenLieu.roi(p, "dong_an", so) : 0;
		long lan = HoSo.congSo(p, soDong, 1);
		if (lan % 5 == 0 && k.tranGio(p, "than_hon", 1, 1) > 0) NguyenLieu.roi(p, "than_hon", 1);
		Chu.chat(p, "Khe nứt đã đóng. " + (nhan > 0 ? "Bạn nhận " + nhan + " Đồng Ấn Cũ" : "Giờ chơi này bạn đã đủ phần Đồng Ấn") + ", tổng cộng đã đóng " + lan + " khe.", ChatFormatting.GREEN);
	}

	static String xa(ServerPlayer p, BlockPos o) {
		if (p.level() != p.level().getServer().overworld()) return "xa, ở thế giới chính";
		return (int) Math.sqrt(p.blockPosition().distSqr(o)) + " khối về phía " + huong(o.getX() - p.getX(), o.getZ() - p.getZ());
	}

	// ---------- Phần thuần ----------
	static int soQuai(int muc, int goc) {
		return goc + 2 * (muc - 1);
	}

	/** Đóng càng sớm càng được nhiều: 3, 2, 1. */
	static int thuongTheoMuc(int muc) {
		return Math.max(1, 4 - muc);
	}

	/** Hướng theo la bàn của game: z âm là Bắc, x dương là Đông. */
	static String huong(double dx, double dz) {
		String[] ten = {"Bắc", "Đông Bắc", "Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc"};
		return ten[Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45), 8)];
	}
}

/** Thả và theo dõi quái có thẻ; khe nứt và thiên tai dùng chung. */
final class TroThaQuai {
	private TroThaQuai() {}

	/** Chỗ đứng được tại cột (x, z), gần độ cao của gan: có nền, hai ô trống và không ngập nước; null khi không có. */
	static BlockPos choDung(ServerLevel w, BlockPos gan, int x, int z) {
		for (int i = 0; i <= 16; i++) {
			BlockPos o = new BlockPos(x, gan.getY() + lech(i), z);
			if (!w.isLoaded(o)) return null;
			if (rong(w, o) && rong(w, o.above()) && !w.getBlockState(o.below()).getCollisionShape(w, o.below()).isEmpty()) return o;
		}
		return null;
	}

	private static boolean rong(ServerLevel w, BlockPos o) {
		return w.getBlockState(o).getCollisionShape(w, o).isEmpty() && w.getFluidState(o).isEmpty();
	}

	/** Thả một con quái mang thẻ quanh gan, cách ít nhất "it" khối, trong suất của trận; thêm con đó vào so. false khi không thả được. */
	static boolean tha(ServerLevel w, EntityType<? extends Mob> loai, BlockPos gan, int banKinh, int it, String the, String ten, UUID tran, List<Mob> so) {
		var r = w.getRandom();
		for (int lan = 0; lan < 8 && SuatQuai.con(tran) > 0; lan++) {
			BlockPos o = choDung(w, gan, gan.getX() + r.nextInt(banKinh * 2 + 1) - banKinh, gan.getZ() + r.nextInt(banKinh * 2 + 1) - banKinh);
			if (o == null || o.distSqr(gan) < it * it) continue;
			Mob m = loai.create(w, EntitySpawnReason.EVENT);
			if (m == null) return false;
			m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, r.nextFloat() * 360, 0);
			m.addTag(the);
			m.setCustomName(Component.literal(ten));
			if (!w.addFreshEntity(m)) return false;
			SuatQuai.nhan(tran, m);
			so.add(m);
			chiNguoi(w, m);
			return true;
		}
		return false;
	}

	/** Bỏ con đã diệt và con biến mất khỏi danh sách; trả số con biến mất, chúng phải được thả bù chứ không tính là đã diệt. */
	static int quet(ServerLevel w, List<Mob> quai) {
		int mat = 0;
		for (int i = quai.size() - 1; i >= 0; i--) {
			Mob m = quai.get(i);
			if (m.isRemoved() && w.getEntity(m.getUUID()) instanceof Mob moi) quai.set(i, m = moi);
			int phan = soPhan(m.isDeadOrDying(), m.getRemovalReason());
			if (phan != 0) quai.remove(i);
			else chiNguoi(w, m);
			if (phan == 2) mat++;
		}
		return mat;
	}

	/** Nhện của game chỉ tự nhắm người ở chỗ tối: thả ra giữa chỗ sáng thì nó đứng nhìn. Chỉ cho nó người gần nhất; loài khác tự nhắm nên không đụng. */
	private static void chiNguoi(ServerLevel w, Mob m) {
		if (!(m instanceof net.minecraft.world.entity.monster.spider.Spider) || m.getTarget() != null || !m.isAlive()) return;
		if (w.getNearestPlayer(m, 32) instanceof ServerPlayer p && !dqchung.Guc.dangGuc(p)) m.setTarget(p);
	}

	// ---------- Phần thuần ----------
	/** Số phận một con quái ở lần xem này: 0 còn đó (kể cả đang nằm trong khúc chưa nạp), 1 đã bị diệt, 2 biến mất mà chưa chết. */
	static int soPhan(boolean chet, Entity.RemovalReason lyDo) {
		if (chet || lyDo == Entity.RemovalReason.KILLED) return 1;
		return lyDo == null || lyDo == Entity.RemovalReason.UNLOADED_TO_CHUNK ? 0 : 2;
	}

	/** Độ lệch thứ i: 0, -1, 1, -2, 2... */
	static int lech(int i) {
		return i % 2 == 0 ? i / 2 : -(i + 1) / 2;
	}
}
