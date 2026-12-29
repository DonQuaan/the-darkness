package dqkhu;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Cách Tĩnh: ngồi bên lửa trại cạnh Rễ. */
final class Tinh {
	private static final int TAM_LUA = 5;
	/** Số giây không cử động, không quay đầu thì coi là treo máy. */
	private static final int TREO = 60;
	/** Vắng người quá số giây này thì phiên đóng. */
	private static final int VANG = 60;
	/** Số nhịp không bấm nữa thì coi là đã buông chuột. */
	private static final int BUONG_CHUOT = 20;

	private record Khoa(BanCo.O o, int i) {}

	static final String DANG_TRAN = "Rễ này đang có trận.";

	private static final class Nguoi {
		/** Tiến độ theo đơn vị 1/(tinhGiay x tinhGiayNhom); giay là số giây đã được tính. */
		int tien, giay, cui, yen;
		Vec3 cho;
		float ngang, doc;
		/** Chồng vừa lấy củi ra, và tới nhịp nào thì nó mới được đem cống. */
		ItemStack chong = ItemStack.EMPTY;
		long chongToi;
	}

	private static final class Phien {
		final BanCo.OSo os;
		final Map<UUID, Nguoi> ai = new HashMap<>();
		/** Số giây liền không ai trong bán kính. */
		int vang;

		Phien(BanCo.OSo os) {
			this.os = os;
		}
	}

	private static final Map<Khoa, Phien> PHIEN = new LinkedHashMap<>();
	/** Số giây đồng hồ chạy mỗi nhịp; chỉ bài thử đặt khác 1. */
	static int heSoThu = 1;
	/** Số giây đã tính của người xong gần nhất, cho bài thử. */
	static int giayXong;

	private Tinh() {}

	static void dangKy() {
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> PHIEN.clear());
	}

	static boolean mo(ServerPlayer p, BanCo.O o, int i) {
		if (!CongTac.bat("khu") || p.level().dimension() != Level.OVERWORLD) return false;
		BanCo.OSo os = BanCo.oSo(o);
		if (os == null || i < 0 || i >= os.re.size() || os.re.get(i).xong || !BanCo.moDuoc(o)) return false;
		if (TranKhu.dangDanh(o, i)) return tuChoi(p, DANG_TRAN);
		if (os.tinh.contains(p.getUUID())) return tuChoi(p, "Ô này bạn đã Tĩnh một Rễ rồi.");
		ServerLevel w = p.level();
		BlockPos re = Re.datCho(w, o, i);
		if (re == null || !ngoiDuoc(p, re, os)) return tuChoi(p, "Lại gần Rễ (chế độ sinh tồn) rồi mới Tĩnh được.");
		if (!coLua(w, re)) return tuChoi(p, "Cần một lửa trại đang cháy cách Rễ không quá " + TAM_LUA + " khối.");
		Khoa k = new Khoa(o, i);
		Phien ph = PHIEN.get(k);
		if (ph == null || ph.os != os) PHIEN.put(k, new Phien(os));
		GopHang.bao(p, "Tĩnh: ngồi trong " + CauHinh.tinhBanKinh + " khối quanh Rễ.");
		return true;
	}

	static boolean dangNgoi(ServerPlayer p, BanCo.O o, int i) {
		Phien ph = PHIEN.get(new Khoa(o, i));
		return CongTac.bat("khu") && ph != null && ph.os == BanCo.oSo(o) && !ph.os.re.get(i).xong && ph.ai.containsKey(p.getUUID());
	}

	/** Đang ngồi Tĩnh trong bán kính của một Rễ nào đó. */
	static boolean dangTinh(ServerPlayer p) {
		for (Khoa k : PHIEN.keySet()) {
			if (!dangNgoi(p, k.o(), k.i())) continue;
			BlockPos re = Re.datCho(p.level(), k.o(), k.i());
			if (re != null && p.position().distanceToSqr(Vec3.atBottomCenterOf(re)) <= (double) CauHinh.tinhBanKinh * CauHinh.tinhBanKinh) return true;
		}
		return false;
	}

	static boolean laCui(ItemStack s) {
		return !s.isEmpty() && s.getComponentsPatch().isEmpty() && (s.is(ItemTags.LOGS) || s.is(Items.STICK) || s.is(ItemTags.COALS));
	}

	/** Người này đang ngồi ở Rễ và đồng hồ riêng đang đứng ở mốc chờ củi. */
	static boolean canCui(ServerPlayer p, BanCo.O o, int i) {
		if (!dangNgoi(p, o, i)) return false;
		Nguoi n = PHIEN.get(new Khoa(o, i)).ai.get(p.getUUID());
		return n.cui < 2 && n.tien >= moc(n);
	}

	static boolean themCui(ServerPlayer p, BanCo.O o, int i) {
		if (!dangNgoi(p, o, i) || p.isCreative() || p.isSpectator() || !laCui(p.getMainHandItem())) return false;
		if (TranKhu.dangDanh(o, i)) return tuChoi(p, DANG_TRAN);
		Nguoi n = PHIEN.get(new Khoa(o, i)).ai.get(p.getUUID());
		if (n.cui >= 2 || n.tien < moc(n)) return tuChoi(p, "Chưa cần thêm củi.");
		n.chong = p.getMainHandItem();
		n.chongToi = p.level().getGameTime() + BUONG_CHUOT;
		p.getMainHandItem().shrink(1);
		n.cui++;
		GopHang.bao(p, "Đã thêm củi.");
		return true;
	}

	/**
	 * Vẫn đang giữ chuột với chồng vừa lấy củi ra: game bấm lại mỗi 4 tick, lần bấm sau mà rơi xuống đường cống là mất cả chồng gỗ.
	 * Buông chuột đủ BUONG_CHUOT nhịp thì chồng ấy cống được như thường.
	 */
	static boolean vuaLayCui(ServerPlayer p, BanCo.O o, int i) {
		if (!dangNgoi(p, o, i)) return false;
		Nguoi n = PHIEN.get(new Khoa(o, i)).ai.get(p.getUUID());
		long nay = p.level().getGameTime();
		if (n.chong != p.getMainHandItem() || nay > n.chongToi) return false;
		n.chongToi = nay + BUONG_CHUOT;
		return true;
	}

	/** Người này đã nhận thưởng của Rễ bằng cách khác (đánh thắng ở chính Rễ đó): phiên Tĩnh dở của họ không trả thêm. */
	static void daThuong(BanCo.O o, int i, UUID u) {
		Phien ph = PHIEN.get(new Khoa(o, i));
		if (ph != null) ph.ai.remove(u);
	}

	/** Cho bộ tự kiểm: dựng thẳng một phiên đang Tĩnh dở, khỏi cần lửa trại. */
	static void thuPhien(BanCo.O o, int i, UUID u, int phanNghin) {
		Nguoi n = new Nguoi();
		n.tien = (int) ((long) dich() * phanNghin / 1000);
		PHIEN.computeIfAbsent(new Khoa(o, i), k -> new Phien(BanCo.oSo(o))).ai.put(u, n);
	}

	/** Cho bộ tự kiểm: rút lại một lần thêm củi. */
	static void boCui(ServerPlayer p, BanCo.O o, int i) {
		PHIEN.get(new Khoa(o, i)).ai.get(p.getUUID()).cui--;
	}

	/** Cho bộ tự kiểm: đặt đồng hồ riêng của một người ở phần nghìn của đích. */
	static void datTien(ServerPlayer p, BanCo.O o, int i, int phanNghin) {
		PHIEN.get(new Khoa(o, i)).ai.get(p.getUUID()).tien = (int) ((long) dich() * phanNghin / 1000);
	}

	static void tick(MinecraftServer s) {
		if (!CongTac.bat("khu")) return;
		ServerLevel w = s.overworld();
		for (var it = PHIEN.entrySet().iterator(); it.hasNext();) {
			var e = it.next();
			Khoa k = e.getKey();
			Phien ph = e.getValue();
			for (int g = 0; g < heSoThu; g++) {
				if (ph.os != BanCo.oSo(k.o()) || ph.os.re.get(k.i()).xong || !ph.os.sang.isEmpty()) {
					if (ph.os == BanCo.oSo(k.o()) && ph.os.re.get(k.i()).xong) tra(w, ph); // người khác dọn Rễ bằng Chiến hay Cống
					it.remove();
					break;
				}
				if (motGiay(w, k, ph)) {
					it.remove();
					break;
				}
			}
		}
	}

	/** Số giây đã tính của một người ở một Rễ, -1 nếu chưa ngồi. */
	static int giay(BanCo.O o, int i, UUID u) {
		Phien ph = PHIEN.get(new Khoa(o, i));
		Nguoi n = ph == null ? null : ph.ai.get(u);
		return n == null ? -1 : n.giay;
	}

	static void xoaHet() {
		PHIEN.clear();
	}

	/** true = đóng phiên (lửa tắt hay vắng người), đồng hồ đã tích bỏ. */
	private static boolean motGiay(ServerLevel w, Khoa k, Phien ph) {
		if (TranKhu.dangDanh(k.o(), k.i())) return false;
		BlockPos re = Re.datCho(w, k.o(), k.i());
		if (re == null || w.players().stream().noneMatch(p -> ngoiDuoc(p, re, ph.os))) return ++ph.vang > VANG;
		ph.vang = 0;
		if (!coLua(w, re)) return true;
		List<ServerPlayer> tinh = new ArrayList<>();
		for (ServerPlayer p : w.players()) {
			if (!ngoiDuoc(p, re, ph.os)) continue;
			Nguoi n = ph.ai.computeIfAbsent(p.getUUID(), u -> new Nguoi());
			boolean dong = !p.position().equals(n.cho) || p.getYRot() != n.ngang || p.getXRot() != n.doc;
			n.yen = dong ? 0 : n.yen + 1;
			n.cho = p.position();
			n.ngang = p.getYRot();
			n.doc = p.getXRot();
			if (n.yen < TREO) tinh.add(p);
		}
		int dich = dich(), buoc = tinh.size() >= 2 ? CauHinh.tinhGiay : CauHinh.tinhGiayNhom;
		List<ServerPlayer> xong = new ArrayList<>();
		for (ServerPlayer p : tinh) {
			Nguoi n = ph.ai.get(p.getUUID());
			int tran = moc(n);
			if (n.tien < tran) {
				n.tien = Math.min(n.tien + buoc, tran);
				n.giay++;
			}
			if (n.tien >= dich) xong.add(p);
			else if (n.cui < 2 && n.tien >= tran) GopHang.bao(p, "Thêm củi vào Rễ");
			else GopHang.bao(p, "Tĩnh " + (long) n.tien * 100 / dich + " %");
		}
		if (xong.isEmpty()) return false;
		for (ServerPlayer p : xong) giayXong = ph.ai.get(p.getUUID()).giay;
		tra(w, ph);
		BanCo.xongRe(k.o(), k.i(), "tinh");
		return false;
	}

	/** Rễ xong: ai đã qua 75 % đồng hồ riêng đều được, kể cả người chậm vài giây. Mỗi người một lần mỗi ô (os.tinh). */
	private static void tra(ServerLevel w, Phien ph) {
		int dich = dich();
		long tt = CauHinh.ttRe[ph.os.sau - 1];
		for (var e : ph.ai.entrySet()) {
			if ((long) e.getValue().tien * 4 < (long) dich * 3 || !ph.os.tinh.add(e.getKey())) continue;
			ServerPlayer p = w.getServer().getPlayerList().getPlayer(e.getKey());
			if (p != null && p.isAlive()) {
				HoSo.congTanTinh(p, tt, "khu");
				GopHang.bao(p, "Rễ đã yên.");
			} else {
				BanCo.no(e.getKey(), tt);
			}
		}
	}

	private static int dich() {
		return CauHinh.tinhGiay * CauHinh.tinhGiayNhom;
	}

	/** Mốc đồng hồ riêng dừng lại: 1/3, 2/3 khi chưa thêm củi, sau đó là đích. */
	private static int moc(Nguoi n) {
		return n.cui >= 2 ? dich() : (int) ((long) dich() * (n.cui + 1) / 3);
	}

	private static boolean ngoiDuoc(ServerPlayer p, BlockPos re, BanCo.OSo os) {
		double r = CauHinh.tinhBanKinh;
		return p.isAlive() && !p.isCreative() && !p.isSpectator() && !Guc.dangGuc(p) && !os.tinh.contains(p.getUUID())
			&& p.position().distanceToSqr(Vec3.atBottomCenterOf(re)) <= r * r;
	}

	/** Chỉ nhìn chunk đã nạp. */
	private static boolean coLua(ServerLevel w, BlockPos re) {
		for (BlockPos q : BlockPos.betweenClosed(re.offset(-TAM_LUA, -TAM_LUA, -TAM_LUA), re.offset(TAM_LUA, TAM_LUA, TAM_LUA))) {
			if (q.distSqr(re) > TAM_LUA * TAM_LUA || w.getChunkSource().getChunkNow(q.getX() >> 4, q.getZ() >> 4) == null) continue;
			BlockState st = w.getBlockState(q);
			if (st.is(BlockTags.CAMPFIRES) && st.getValue(CampfireBlock.LIT)) return true;
		}
		return false;
	}

	private static boolean tuChoi(ServerPlayer p, String t) {
		GopHang.bao(p, t);
		return false;
	}
}
