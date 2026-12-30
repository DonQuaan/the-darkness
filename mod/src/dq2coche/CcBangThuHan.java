package dq2coche;

import dq2nen.*;
import dq2quai.SoQuai;
import dqchung.*;
import java.util.*;
import java.util.function.ToDoubleFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;

/** Bảng thù hận: quái tinh nhuệ và trùm đánh người có nhiều thù nhất (sát thương, hồi máu, đỡ khiên, khiêu khích). */
public final class CcBangThuHan implements CoChe {
	private record Thu(Mob con, Map<UUID, Double> diem) {}
	private final Map<UUID, Thu> bang = new HashMap<>();
	private double mauTinh;
	@Override
	public void mo(KhungCoChe k) {
		double giu = k.so("giu", 0.97), hon = k.so("hon", 1.1), doDon = k.so("do", 12), khieu = k.so("khieu", 20), hoiMau = k.so("hoiMau", 0.5), vaiDo = k.so("vaiDo", 1.5);
		double ban = Math.min(16, k.so("ban", 8)), xa = k.so("xa", 32); int hoi = k.nguyen("hoi", 160); mauTinh = k.so("mauTinh", 45);
		LopDon.nghe((d, st) -> { // cả đòn thường lẫn chiêu; chạy ngay trong lúc tính sát thương nên phải tự bắt lỗi
			try { if (!k.bat() || !(d.doi() instanceof Mob m)) return;
				String vai = Noi.vai.vai(d.nguoi());
				cong(m, d.nguoi(), st * (vai.equals("thiet_ve") || vai.equals("hiep_si") ? vaiDo : 1));
			} catch (RuntimeException e) { Khoi2.LOG.error("[2.0] bang thu han: loi khi ghi thu", e); }
		});
		k.biDanh((p, e, s, st) -> { if (CcThanhKhiLuc.daDo(p.isBlocking(), st) && e instanceof Mob m) cong(m, p, doDon); });
		k.moiNguoi(10, p -> {
			if (!p.isBlocking() || !p.isShiftKeyDown() || p.isCreative() || Guc.dangGuc(p) || k.conHoi(p, "khieu") > 0) return;
			var ds = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(ban), m -> !m.isNoAi() && GayDon.duoc(p, m) && p.hasLineOfSight(m) && tinhNhue(m.entityTags(), m.getMaxHealth(), mauTinh));
			if (ds.isEmpty()) return; k.hoi(p, "khieu", hoi); int theo = 0;
			for (Mob m : ds) {
				cong(m, p, khieu); Thu t = bang.get(m.getUUID());
				if (t != null) { t.diem.put(p.getUUID(), khieuKhich(t.diem, khieu)); if (nham(m, p)) theo++; }
			}
			k.nhanh(p, theo > 0 ? "Bạn khiêu khích " + theo + " kẻ địch!" : "Khiêu khích không ăn thua với kẻ địch này.", ChatFormatting.GOLD);
		});
		k.moiNguoi(20, p -> { // máu hồi được trong lúc giao chiến cũng sinh thù
			float[] cu = k.nho(p, "mau", () -> new float[] {p.getHealth()});
			double them = (p.getHealth() - cu[0]) * hoiMau; cu[0] = p.getHealth();
			if (them > 0 && Nhip2.tuGiaoChien(p) < 200) for (Thu t : bang.values()) t.diem.computeIfPresent(p.getUUID(), (u, v) -> v + them);
		});
		k.moiNhip(20, s -> bang.values().removeIf(t -> {
			if (!t.con.isAlive() || t.con.isRemoved()) return true;
			t.diem.replaceAll((u, v) -> v * giu);
			t.diem.entrySet().removeIf(e -> e.getValue() < 0.5 || !conTrongTran(s.getPlayerList().getPlayer(e.getKey()), t.con, xa));
			chiNguoi(k, s, t, xa, hon);
			return t.diem.isEmpty();
		}));
		// Họ piglin còn thù người đứng ngoài tầm nhìn thì phải sửa ngay tick ấy: đợi nhịp 20 tick là con quái có khi đã chạy vào tầm người kia, kết quả tuỳ may rủi.
		// Đi qua k.sau để lỗi vẫn được khung đếm; bảng trống thì không làm gì
		Nhip2.moi(1, s -> {
			if (!bang.isEmpty() && k.bat()) k.sau(1, () -> bang.values().forEach(t -> { if (thuNgoaiTam(s, t.con)) chiNguoi(k, s, t, xa, hon); }));
		});
		k.dongServer(bang::clear); k.trang("minecraft:shield", (p, man) -> veBang(p, man, hoi, xa), (p, nut) -> {});
	}

	/** Chọn người con này nên đánh rồi chỉ nó sang; đang đánh đúng người thì chỉ ghi lại mối thù. */
	private static void chiNguoi(KhungCoChe k, MinecraftServer s, Thu t, double xa, double hon) {
		Mob m = t.con; if (m.isNoAi()) return;
		double tam = SoQuai.tamNham(m, xa); ServerPlayer dang = m.getTarget() instanceof ServerPlayer x ? x : null;
		// hệ vai cũng ép mục tiêu, không giành; Thiết Vệ đứng ngoài tầm nhìn thì thân ấy không giữ nổi nên không tính
		if (dang != null && conTrongTran(dang, m, xa) && cach(m, dang) <= tam && Noi.vai.vai(dang).equals("thiet_ve")) { giuThu(m, dang); return; }
		UUID chon = chon(trongTam(t.diem, u -> { ServerPlayer p = s.getPlayerList().getPlayer(u); return conTrongTran(p, m, xa) ? cach(m, p) : Double.POSITIVE_INFINITY; }, tam), dang == null ? null : dang.getUUID(), hon);
		if (chon == null) return;
		ServerPlayer p = s.getPlayerList().getPlayer(chon);
		if (p == dang) giuThu(m, p);
		else if (nham(m, p)) k.nhanh(p, m.getName().getString() + " quay sang đánh bạn.", ChatFormatting.RED);
	}
	private static boolean thuNgoaiTam(MinecraftServer s, Mob m) {
		if (!(m instanceof AbstractPiglin) || !m.isAlive() || m.isRemoved()) return false;
		return thuNgoaiTam(m.getBrain(), u -> { ServerPlayer p = s.getPlayerList().getPlayer(u); return p == null ? 0 : p.level() == m.level() ? p.distanceTo(m) : Double.POSITIVE_INFINITY; }, SoQuai.tamNham(m, Double.MAX_VALUE));
	}
	/** Mối thù trong não đang là của người đứng xa hơn tam; không thù ai, hay thân không có ô mối thù, thì false. */
	static boolean thuNgoaiTam(Brain<?> nao, ToDoubleFunction<UUID> cach, double tam) {
		return nao.hasMemoryValue(MemoryModuleType.ANGRY_AT) && cach.applyAsDouble(nao.getMemory(MemoryModuleType.ANGRY_AT).orElseThrow()) > tam;
	}
	/** Ép mục tiêu; false khi con ấy không chịu đổi (warden...), không giữ nổi người ở xa hay khuất, hoặc đang bị Thiết Vệ giữ: hệ vai thắng, không giành. */
	private static boolean nham(Mob m, ServerPlayer p) {
		ServerPlayer giu = dq2vai.VaiThietVe.nguoiGiuMat(m); if (giu != null && giu != p || cach(m, p) > SoQuai.tamNham(m, Double.MAX_VALUE)) return false;
		SoQuai.nham(m, p);
		return m.getTarget() == p;
	}
	/**
	 * Đang đánh đúng người thì vẫn ghi lại mối thù mỗi nhịp, và ngay trong tick thấy mối thù là của người ngoài tầm. Game có thể tự chọn người này mà mối thù còn là của người khác đứng ngoài tầm; tầm xét mối thù
	 * lại là số dùng chung cho mọi con có não, con khác vừa quét quanh nó (dân làng, thú: 16 khối) thì người ngoài 12 khối thành trong tầm và brute bỏ người đang đánh.
	 */
	private static void giuThu(Mob m, ServerPlayer p) {
		if (!SoQuai.danhTheoTri(m)) return;
		ServerPlayer giu = dq2vai.VaiThietVe.nguoiGiuMat(m); if (giu == null || giu == p) ghiThu(m.getBrain(), p);
	}
	/** Chỉ ghi mối thù, để yên ô mục tiêu; thân không có ô mối thù (hoglin, breeze) thì game bỏ qua. */
	static void ghiThu(Brain<?> nao, LivingEntity p) { SoQuai.nhoDich(nao, p, false); }
	/** Khoảng cách tới con quái; khuất tới mức nó không giữ nổi thì coi như ở ngoài mọi tầm. */
	private static double cach(Mob m, ServerPlayer p) { return SoQuai.conThay(m, p) ? p.distanceTo(m) : Double.POSITIVE_INFINITY; }
	/** Chỉ những người đứng trong tầm; bảng gốc giữ nguyên nên họ lại gần thì thù cũ còn đủ. */
	static Map<UUID, Double> trongTam(Map<UUID, Double> diem, ToDoubleFunction<UUID> cach, double tam) {
		Map<UUID, Double> gan = new HashMap<>(diem); gan.keySet().removeIf(u -> cach.applyAsDouble(u) > tam); return gan;
	}
	/** Phần ghi não của SoQuai.nham (mối thù và mục tiêu), để bài thử của gói gọi trên não thật mà không cần dựng cả con quái. */
	static void nhoDich(Brain<?> nao, LivingEntity p) { SoQuai.nhoDich(nao, p, true); }
	private void veBang(ServerPlayer p, Man man, int hoi, double xa) {
		man.them(Khoi.muc("Gây sát thương, hồi máu khi đang đánh và đỡ đòn bằng khiên đều sinh thù. Quái tinh nhuệ, trùm đánh người nhiều thù nhất; đang đánh Thiết Vệ thì ở yên."));
		man.them(Khoi.muc("Ngồi và giơ khiên để khiêu khích những con đứng gần, mỗi " + hoi / 20 + " giây một lần."));
		var gan = bang.values().stream().filter(t -> t.con.level() == p.level() && t.con.distanceToSqr(p) <= xa * xa && !t.diem.isEmpty()).limit(4).toList();
		for (Thu t : gan) {
			man.them(Khoi.dong(t.con.getName().getString()).mau("gold")); double cao = Collections.max(t.diem.values());
			t.diem.forEach((u, v) -> { if (p.level().getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer q) man.them(Khoi.thanh(q.getName().getString(), v / cao)); });
		}
		if (gan.isEmpty()) man.them(Khoi.dong("Chưa có kẻ nào quanh bạn đang ghi thù."));
	}
	private void cong(Mob m, ServerPlayer p, double diem) {
		if (!(diem > 0) || !GayDon.duoc(p, m) || !tinhNhue(m.entityTags(), m.getMaxHealth(), mauTinh)) return;
		if (bang.size() >= 64 && !bang.containsKey(m.getUUID())) return;
		bang.computeIfAbsent(m.getUUID(), u -> new Thu(m, new HashMap<>())).diem.merge(p.getUUID(), diem, Double::sum);
	}
	private static boolean conTrongTran(ServerPlayer p, Mob m, double xa) {
		return p != null && p.isAlive() && !p.isSpectator() && !p.isCreative() && p.level() == m.level() && !Guc.dangGuc(p) && p.distanceToSqr(m) <= xa * xa;
	}
	/** Trùm, quái tinh nhuệ, hung thần, hoặc con có máu tối đa từ nguong trở lên. */
	static boolean tinhNhue(Set<String> the, double mauToiDa, double nguong) {
		return mauToiDa >= nguong || the.contains("dqboss") || the.contains("dqraid.boss") || the.contains("dqquai.hang.tinhnhue") || the.contains("dqquai.hang.hungthan");
	}
	/** Người quái nên đánh: giữ người đang đánh cho tới khi kẻ khác hơn họ từ hon lần; bảng rỗng thì null. */
	static UUID chon(Map<UUID, Double> diem, UUID dangDanh, double hon) {
		UUID cao = diem.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
		return cao != null && diem.containsKey(dangDanh) && diem.get(cao) < diem.get(dangDanh) * hon ? dangDanh : cao;
	}
	/** Điểm của người vừa khiêu khích: vượt hẳn người đang đứng đầu. */
	static double khieuKhich(Map<UUID, Double> diem, double them) { return diem.values().stream().mapToDouble(Double::doubleValue).max().orElse(0) * 1.2 + them; }
}
