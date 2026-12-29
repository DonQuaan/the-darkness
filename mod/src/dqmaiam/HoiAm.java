package dqmaiam;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import org.jspecify.annotations.Nullable;

/** Đang nghỉ, đang cày, nạp, vơi, lúc vắng. */
final class HoiAm {
	/** Chưa từng xảy ra: đủ lớn so với mọi ngưỡng, cộng thêm không tràn. */
	private static final int LAU = 1 << 20;
	/** Số giây giữa hai dòng trên thanh hành động. */
	private static final int BAO_GIAY = 5;

	/** Cửa sang L2 và cờ server; bài thử thay được. */
	static Function<ServerPlayer, SoNha.@Nullable Lo> trongNha = Bep::trongNha;
	static Function<SoNha.Lo, @Nullable Boolean> chay = Bep::chay;
	static Predicate<MinecraftServer> rieng = MinecraftServer::isDedicatedServer;
	static BiConsumer<ServerPlayer, String> gui = (p, t) -> p.sendOverlayMessage(Component.literal(t));

	private static final class TT {
		/** Giây từ lần đánh hay bị đánh, và từ lần cày gần nhất. */
		int yen = LAU, tuCay = LAU;
		/** Giây liền không quay đầu, không mở màn. */
		int dung;
		float yaw = Float.NaN, pitch;
		int nghiLien, bao, giayCay;
		boolean daBaoTran;
		/** Lò đang nghỉ; null = không nghỉ. */
		SoNha.@Nullable Lo lo;
	}

	/** tick = lúc vào; thay = dấu thời gian đọc ngay lúc vào, 0 nếu hồ sơ chưa nạp. */
	private record Cho(int tick, long thay) {}

	private static final Map<UUID, TT> NGUOI = new HashMap<>();
	private static final Map<UUID, Cho> CHO = new LinkedHashMap<>();
	private static int nhipTinh = -1;

	private HoiAm() {}

	static void dangKy() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> don(e, nguon.getEntity()));
		// đòn kết liễu không qua AFTER_DAMAGE
		ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> don(e, nguon.getEntity()));
		PlayerBlockBreakEvents.AFTER.register((w, ai, o, khoi, be) -> {
			if (w.isClientSide() || !(ai instanceof ServerPlayer p) || !CongTac.bat("maiam")) return;
			if (khoi.is(BlockTags.MINEABLE_WITH_PICKAXE) || khoi.is(BlockTags.LOGS)) cua(p.getUUID()).tuCay = 0;
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((cu, moi, conSong) -> hoiSinh(moi, conSong));
		ServerTickEvents.END_SERVER_TICK.register(HoiAm::traCho);
		TuKiemMaiAmHoi.khoiDong();
	}

	private static TT cua(UUID u) {
		return NGUOI.computeIfAbsent(u, k -> new TT());
	}

	private static boolean laQuai(Entity e) {
		if (e instanceof Enemy) return true;
		for (String t : e.entityTags()) if (t.startsWith("dqboss")) return true;
		return false;
	}

	private static void don(LivingEntity nan, @Nullable Entity ke) {
		if (ke == null || ke == nan || !(nan instanceof ServerPlayer || ke instanceof ServerPlayer) || !CongTac.bat("maiam")) return;
		if (ke instanceof ServerPlayer p) trung(p, nan);
		if (nan instanceof ServerPlayer p) trung(p, ke);
	}

	private static void trung(ServerPlayer p, Entity kia) {
		TT t = cua(p.getUUID());
		t.yen = 0;
		if (laQuai(kia) && !kia.entityTags().contains("quantri.spawner")) t.tuCay = 0;
	}

	/** Tính từ giây này là đang cày, y như sau một đòn vào quái. */
	static void cay(ServerPlayer p) {
		cua(p.getUUID()).tuCay = 0;
	}

	/** Vừa vào hay vừa sống lại: phải được yên lại từ đầu, để thoát ra vào không đầy máu hấp thụ ngay. */
	private static void batYen(ServerPlayer p) {
		cua(p.getUUID()).yen = 0;
	}

	/** conSong = về từ End, không phải chết. */
	static void hoiSinh(ServerPlayer p, boolean conSong) {
		if (!conSong && CongTac.bat("maiam")) batYen(p);
	}

	static double giay(ServerPlayer p) {
		return HoSo.docThuc(p, "maiam.hoi");
	}

	static int tranGiay(ServerPlayer p) {
		return NangLo.bang(NangLo.bacTinh(p)).tran() * 60;
	}

	static boolean dangNghi(ServerPlayer p) {
		TT t = NGUOI.get(p.getUUID());
		return t != null && t.lo != null;
	}

	/** Giây nghỉ liền. */
	static int nghiLien(ServerPlayer p) {
		TT t = NGUOI.get(p.getUUID());
		return t == null ? 0 : t.nghiLien;
	}

	static boolean dangCay(ServerPlayer p) {
		TT t = NGUOI.get(p.getUUID());
		return t != null && t.giayCay > 0;
	}

	/** Giây không đánh, không bị đánh. */
	static int yen(ServerPlayer p) {
		TT t = NGUOI.get(p.getUUID());
		return t == null ? LAU : t.yen;
	}

	/** Đủ yên như điều kiện nghỉ ở lò: không đang cày, đã yên cayGiay giây, chưa đứng nhìn một chỗ quá yenGiay. */
	static boolean yenDu(ServerPlayer p) {
		TT t = NGUOI.get(p.getUUID());
		return t == null || t.giayCay == 0 && t.yen >= CauHinh.cayGiay && t.dung <= CauHinh.yenGiay;
	}

	/** Người đầu tiên được hỏi trong tick tính luôn cho cả server, để ai nghỉ cùng lò cũng thấy nhau. */
	static void moiGiay(ServerPlayer p) {
		if (!CongTac.bat("maiam")) return;
		MinecraftServer s = p.level().getServer();
		if (s.getTickCount() == nhipTinh) return;
		nhipTinh = s.getTickCount();
		nhip(s);
	}

	/** Một nhịp giây của cả server. */
	static void nhip(MinecraftServer s) {
		if (!CongTac.bat("maiam") || SoNha.so.ngung) {
			NGUOI.clear();
			return;
		}
		List<ServerPlayer> ds = s.getPlayerList().getPlayers();
		int giay = DqMaiAm.heSoThu;
		Map<Integer, Integer> cungLo = new HashMap<>();
		for (ServerPlayer p : ds) {
			TT t = cua(p.getUUID());
			t.yen = Math.min(LAU, t.yen + giay);
			// giây có đòn cộng thêm cayGiay giây sau đó
			t.giayCay = Math.clamp(CauHinh.cayGiay + 1 - t.tuCay, 0, giay);
			t.tuCay = Math.min(LAU, t.tuCay + giay);
			if (p.getYRot() != t.yaw || p.getXRot() != t.pitch || p.containerMenu != p.inventoryMenu) t.dung = 0;
			else t.dung = Math.min(LAU, t.dung + giay);
			t.yaw = p.getYRot();
			t.pitch = p.getXRot();
			t.lo = loNghi(p, t);
			if (t.lo != null) cungLo.merge(t.lo.id, 1, Integer::sum);
		}
		for (ServerPlayer p : ds) {
			TT t = cua(p.getUUID());
			if (t.lo != null) nap(p, t, giay, cungLo.get(t.lo.id) >= 2 ? CauHinh.dongNguoi : 1);
			else {
				t.nghiLien = 0;
				t.bao = 0;
				t.daBaoTran = false;
			}
			double co = giay(p);
			if (t.giayCay > 0 && co > 0 && Nep.coHieuLuc(p)) HoSo.ghiThuc(p, "maiam.hoi", co - Math.min(t.giayCay, co));
		}
	}

	private static SoNha.@Nullable Lo loNghi(ServerPlayer p, TT t) {
		if (!p.isAlive() || p.isCreative() || p.isSpectator() || Guc.dangGuc(p)) return null;
		if (t.yen < CauHinh.cayGiay || t.dung > CauHinh.yenGiay || TreoMay.dangTreo(p)) return null;
		SoNha.Lo l = trongNha.apply(p);
		return l != null && Boolean.TRUE.equals(chay.apply(l)) ? l : null;
	}

	private static void nap(ServerPlayer p, TT t, int giay, double he) {
		t.nghiLien += giay;
		if (HoSo.docSo(p, "maiam.nghi") != t.lo.id) HoSo.ghiSo(p, "maiam.nghi", t.lo.id);
		int tran = tranGiay(p);
		double co = giay(p);
		if (co < tran) {
			co = Math.min(tran, co + NangLo.bang(NangLo.bacTinh(p)).nap() * giay * he);
			HoSo.ghiThuc(p, "maiam.hoi", co);
		}
		if (co <= 0) return;
		if (co >= tran) {
			if (!t.daBaoTran) bao(p, co, tran);
			t.daBaoTran = true;
			return;
		}
		t.daBaoTran = false;
		t.bao += giay;
		if (t.bao < BAO_GIAY) return;
		t.bao = 0;
		bao(p, co, tran);
	}

	private static void bao(ServerPlayer p, double co, int tran) {
		gui.accept(p, "Hơi Ấm " + (long) (co / 60) + "/" + tran / 60 + " phút");
	}

	/** Hồ sơ của người giả nạp sau JOIN nên tính lúc vắng ở tick sau. */
	static void vao(ServerPlayer p) {
		batYen(p);
		CHO.put(p.getUUID(), new Cho(p.level().getServer().getTickCount(), HoSo.docSo(p, "maiam.thay")));
	}

	private static void traCho(MinecraftServer s) {
		if (CHO.isEmpty() || DqMaiAm.may == null) return;
		for (var it = CHO.entrySet().iterator(); it.hasNext();) {
			var e = it.next();
			Cho c = e.getValue();
			if (s.getTickCount() <= c.tick()) continue;
			it.remove();
			ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
			if (p != null) vaoXong(p, c.thay() != 0 ? c.thay() : HoSo.docSo(p, "maiam.thay"));
		}
	}

	/** Trả phần lúc vắng rồi đóng dấu bây giờ, kể cả khi "maiam.vang" tắt để lúc bật lên không trả bù. */
	static void vaoXong(ServerPlayer p, long thay) {
		// hệ tắt thì không đọc, không ghi gì vào hồ sơ
		if (!CongTac.bat("maiam")) return;
		long nay = DqMaiAm.gio.getAsLong();
		if (CongTac.bat("maiam.vang") && !SoNha.so.ngung && rieng.test(p.level().getServer()) && NangLo.bac(p) >= 1 && thay > 0 && nay > thay) {
			double tran = tranGiay(p) * CauHinh.vangTran;
			double co = giay(p);
			if (co < tran) HoSo.ghiThuc(p, "maiam.hoi", Math.min(tran, co + (nay - thay - SoNha.msTat(thay, nay)) / 3_600_000.0 * CauHinh.vangPhutMoiGio * 60));
		}
		DqMaiAm.dauThay(p); // chỉ ghi cho người đã có bậc lò
	}

	static void quen(UUID u) {
		NGUOI.remove(u);
		CHO.remove(u);
	}
}
