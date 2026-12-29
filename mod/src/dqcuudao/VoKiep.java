package dqcuudao;

import dqboss.BossApi;
import dqboss.RaidApi;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.SuatTai;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quantri.VungBaoVe;

/** Võ kiếp: trận một mình với boss, chỉ server riêng. */
final class VoKiep {
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");
	/** Thẻ trên boss của võ kiếp. */
	static final String THE = "dqcuudao.kiep";
	/** Số giây được ở ngoài tầm trước khi tính là bỏ trận. */
	static final int XA_GIAY = 10;
	private static final int PHUT_DANH_HO = 1;
	private static final String DOI_CHE_DO = "Bạn đổi chế độ chơi giữa trận, võ kiếp thất bại.";

	/** Trận đang diễn; cả server chỉ một. */
	static final class Tran {
		UUID ai;
		int canh;
		String ma;
		RaidApi.Boss boss;
		SuatTai.The suat;
		ServerLevel w;
		/** Chỗ gọi boss, tâm để đo khoảng cách. */
		Vec3 cho;
		/** Số giây còn lại, số giây liền đã ở ngoài tầm. */
		int con, xa;
	}

	static @Nullable Tran tran;
	/** Người -> nhịp server hết phải chờ. */
	static final Map<UUID, Integer> CHO = new HashMap<>();

	/** Các nguồn bên ngoài; bài thử thay được. */
	static BooleanSupplier raid = () -> dqraid.RaidApi.dangBao() || dqraid.RaidApi.dangDanh();
	static BooleanSupplier trangMau = VoKiep::dangTrangMau;
	static BooleanSupplier vanKhep = () -> FabricLoader.getInstance().getObjectShare().get("dqtoiuu:dangKhep") instanceof BooleanSupplier b && b.getAsBoolean();
	static BiPredicate<ServerLevel, BlockPos> bossGan = (w, p) -> RaidApi.coTranGan(w, Vec3.atCenterOf(p));
	static BiFunction<ServerLevel, BlockPos, @Nullable String> nhaGan = (w, p) -> BossApi.ganNha(w, p, CauHinh.tranhNha);
	static DoubleSupplier nhipMs = () -> DqCuuDao.may == null ? 0 : SuatTai.nhipNs(DqCuuDao.may) / 1e6;
	static Predicate<SuatTai.The> duocChay = SuatTai.The::duocChay;

	private VoKiep() {}

	static void dangKy() {
		ServerPlayerEvents.LEAVE.register(p -> {
			if (cua(p)) ketThuc(p, "Bạn thoát giữa võ kiếp.", CauHinh.choPhut);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> {
			if (e instanceof ServerPlayer p && cua(p)) ketThuc(p, "Bạn đã chết, võ kiếp thất bại.", CauHinh.choPhut);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> huy("server dung", false));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			tran = null;
			CHO.clear();
		});
	}

	private static boolean cua(ServerPlayer p) {
		return tran != null && tran.ai.equals(p.getUUID());
	}

	/** Mã boss của một người ở một cảnh: tất định, để người trượt gặp lại đúng con đó. */
	static String maBoss(UUID id, int canh) {
		List<String> ds = (canh == 2 ? CauHinh.trucCo : CauHinh.kimDan).boss();
		return ds.get(Math.floorMod(id.hashCode(), ds.size()));
	}

	/** null = đã mở. */
	static @Nullable String mo(ServerPlayer p) {
		MinecraftServer s = p.level().getServer();
		// đứng đầu: chơi đơn không có dqboss, dqraid
		if (!s.isDedicatedServer()) return "Võ kiếp chỉ có trên server riêng.";
		if (!CongTac.bat("cuudao") || !CongTac.bat("cuudao.kiep")) return "Độ kiếp đang tắt.";
		if (!TuVi.daMo(p)) return "Bạn chưa khai mở.";
		if (!p.isAlive() || p.isSpectator() || p.isCreative() || Guc.dangGuc(p)) return "Lúc này bạn chưa đánh được.";
		ServerLevel w = p.level();
		if (w.dimension() != Level.OVERWORLD) return "Võ kiếp chỉ mở ở Overworld.";
		int canh = CanhGioi.cua(p) + 1;
		if (canh > 3 || !CanhGioi.canKiep(canh)) return "Cảnh giới kế không cần võ kiếp.";
		if (HoSo.docSo(p, "cuudao.qua") == canh) return "Bạn đã qua kiếp này, chỉ còn đột phá.";
		List<String> thieu = CanhGioi.thieu(p, canh);
		if (!thieu.isEmpty()) return String.join(" ", thieu);
		int cho = CHO.getOrDefault(p.getUUID(), 0) - s.getTickCount();
		if (cho > 0) return "Còn phải chờ " + Math.ceilDiv(cho, 20) + " giây.";
		if (tran != null) return "Đang có một võ kiếp khác, đợi xong đã.";
		if (raid.getAsBoolean()) return "Đang có raid.";
		if (trangMau.getAsBoolean()) return "Đang trăng máu.";
		if (vanKhep.getAsBoolean() || nhipMs.getAsDouble() > CauHinh.nhipMs) return "Server đang nặng, thử lại sau.";
		if (w.getDifficulty() == Difficulty.PEACEFUL) return "Thế giới đang Yên bình, không gọi được boss.";
		if (bossGan.test(w, p.blockPosition())) return "Đang có trận boss gần đây.";
		String[] vi = {"Hãy ra chỗ đất trống, hở trời."};
		BlockPos o = timCho(p, vi);
		if (o == null) return vi[0];

		Tran t = new Tran();
		t.ai = p.getUUID();
		t.canh = canh;
		t.ma = maBoss(t.ai, canh);
		t.w = w;
		t.cho = Vec3.atBottomCenterOf(o);
		t.con = CauHinh.hanGiay;
		t.suat = SuatTai.xin(SuatTai.Loai.DO_KIEP, "cuudao", () -> tran == t);
		if (t.suat == null) return "Server đang bận, thử lại sau.";
		CauHinh.Boss he = canh == 2 ? CauHinh.trucCo : CauHinh.kimDan;
		t.boss = RaidApi.goiKhongQua(t.ma, w, t.cho, he.mau(), he.satThuong(), 1, THE);
		if (t.boss == null) {
			SuatTai.tra(t.suat);
			return "Không gọi được boss ở đây.";
		}
		tran = t;
		LOG.info("[CuuDao] vo kiep: {} canh {} boss {}", p.getGameProfile().name(), canh, t.ma);
		return null;
	}

	/** Chỗ đất hở trời quanh người chơi, xa nhà và vùng bảo vệ; null thì vi[0] là lý do. */
	private static @Nullable BlockPos timCho(ServerPlayer p, String[] vi) {
		ServerLevel w = p.level();
		for (int xa = 8; xa <= 14; xa += 3) {
			for (int i = 0; i < 8; i++) {
				double g = Math.PI * i / 4;
				int x = (int) Math.floor(p.getX() + Math.cos(g) * xa), z = (int) Math.floor(p.getZ() + Math.sin(g) * xa);
				if (!w.hasChunk(x >> 4, z >> 4)) continue;
				BlockPos o = new BlockPos(x, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
				if (Math.abs(o.getY() - p.getY()) > 16 || !w.canSeeSky(o) || !w.getFluidState(o.below()).isEmpty()) continue;
				AABB hop = new AABB(x - 1, o.getY(), z - 1, x + 2, o.getY() + 4, z + 2);
				if (!w.noCollision(hop) || w.containsAnyLiquid(hop)) continue;
				if (VungBaoVe.gan(w, o, 0)) {
					vi[0] = "Đang ở trong vùng bảo vệ.";
					continue;
				}
				String nha = nhaGan.apply(w, o);
				if (nha != null) {
					vi[0] = "Không mở được ở đây: " + nha + ".";
					continue;
				}
				return o;
			}
		}
		return null;
	}

	static boolean dang(ServerPlayer p) {
		return cua(p);
	}

	private static boolean doiCheDo(ServerPlayer p) {
		return p.isCreative() || p.isSpectator();
	}

	/** Mỗi nhịp, khi đang có trận: đổi sang sáng tạo hay khán giả là thua ngay, không đợi nhịp giây. */
	static void moiNhip(MinecraftServer s) {
		Tran t = tran;
		if (t == null) return;
		ServerPlayer p = s.getPlayerList().getPlayer(t.ai);
		if (p != null && doiCheDo(p)) ketThuc(p, DOI_CHE_DO, CauHinh.choPhut);
	}

	/** Mỗi giây, khi hệ bật. */
	static void nhip(MinecraftServer s) {
		Tran t = tran;
		if (t == null) return;
		ServerPlayer p = s.getPlayerList().getPlayer(t.ai);
		if (t.boss.biHa()) ketThuc(p, "", 0);
		else if (p == null) ketThuc(null, "", CauHinh.choPhut);
		else if (!p.isAlive()) ketThuc(p, "Bạn đã chết, võ kiếp thất bại.", CauHinh.choPhut);
		else if (raid.getAsBoolean()) ketThuc(p, "Raid cắt ngang, võ kiếp dừng.", 0);
		else if (!CongTac.bat("cuudao.kiep") || !t.suat.conGiu() || !duocChay.test(t.suat)) ketThuc(p, "Võ kiếp tạm dừng, bạn mở lại sau.", 0);
		else if (!t.boss.conDau()) ketThuc(p, "Boss đã biến mất, võ kiếp dừng.", 0);
		else if (Guc.dangGuc(p)) ketThuc(p, "Bạn đã gục, võ kiếp thất bại.", CauHinh.choPhut);
		else if (p.level() != t.w) ketThuc(p, "Bạn đã rời Overworld, võ kiếp thất bại.", CauHinh.choPhut);
		else {
			t.xa = p.position().distanceTo(t.cho) > CauHinh.xa ? t.xa + 1 : 0;
			if (t.xa > XA_GIAY) ketThuc(p, "Bạn đi quá xa, võ kiếp thất bại.", CauHinh.choPhut);
			// chunk đã dỡ thì không phải lỗi của người đánh
			else if (--t.con <= 0) ketThuc(p, "Hết giờ võ kiếp.", t.boss.than() == null ? 0 : CauHinh.choPhut);
		}
	}

	static void huy(String lyDo, boolean phaiCho) {
		Tran t = tran;
		if (t == null) return;
		LOG.info("[CuuDao] huy vo kiep: {}", lyDo);
		ketThuc(t.w.getServer().getPlayerList().getPlayer(t.ai), "Võ kiếp dừng.", phaiCho ? CauHinh.choPhut : 0);
	}

	/** Mọi đường kết thúc đi qua đây. Boss đã bị hạ thì xét qua kiếp, không thì xoá boss và bắt chờ. */
	private static void ketThuc(@Nullable ServerPlayer p, String vi, int phut) {
		Tran t = tran;
		if (t == null) return;
		tran = null;
		SuatTai.tra(t.suat);
		if (t.boss.biHa()) {
			if (p != null && doiCheDo(p)) {
				cho(t, CauHinh.choPhut);
				p.sendSystemMessage(Component.literal(DOI_CHE_DO));
			} else if (p != null && CongTac.bat("cuudao")) xetQua(p, t);
			return;
		}
		t.boss.tan();
		cho(t, phut);
		if (p != null) p.sendSystemMessage(Component.literal(vi));
	}

	private static void xetQua(ServerPlayer p, Tran t) {
		Map<UUID, Float> gop = t.boss.gop();
		double tong = 0;
		for (float st : gop.values()) tong += st;
		if (tong > 0 && gop.getOrDefault(t.ai, 0f) / tong >= CauHinh.phanCong) {
			CanhGioi.quaKiep(p, t.canh);
			p.sendSystemMessage(Component.literal("Bạn đã qua võ kiếp. Giờ có thể đột phá."));
		} else {
			cho(t, PHUT_DANH_HO);
			p.sendSystemMessage(Component.literal("Người khác đánh hộ quá nhiều, kiếp này chưa tính."));
		}
	}

	private static void cho(Tran t, int phut) {
		if (phut > 0) CHO.put(t.ai, t.w.getServer().getTickCount() + phut * 1200);
	}

	private static boolean dangTrangMau() {
		try {
			return Class.forName("anchikai.ssbm.ServerSideBloodMoon").getField("bloodMoonActive").getBoolean(null);
		} catch (ClassNotFoundException e) {
			return false; // không có mod trăng máu
		} catch (ReflectiveOperationException e) {
			LOG.error("[CuuDao] khong doc duoc trang mau: {}", e.toString());
			return false;
		}
	}
}
