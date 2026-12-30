package dq2coche;

import dq2nen.*;
import dqchung.*;
import java.util.Arrays;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.AbstractVillager;

/** Ngã rẽ lời thề: đủ phẩm thì chọn một trong ba lời thề, mỗi lời một chuỗi ba bước việc; đổi lời thì trả cấp kinh nghiệm. */
public final class CcNgaReLoiThe implements CoChe {
	static final String[] TEN = {"Bảo hộ", "Săn đuổi", "Tri thức"};
	private static final String[] DANH = {"Người Bảo Hộ", "Kẻ Săn Đuổi", "Người Giữ Sử"};
	private static final String[] VIEC = {"Hạ quái khi dân làng, golem sắt, thú nuôi của bạn hay người chơi khác đứng cách bạn không quá 12 khối.",
		"Hạ quái ngoài trời ban đêm, hoặc hạ loài quái lạ của vùng đất bất cứ lúc nào.", "Đặt chân tới những vùng đất khác nhau, mỗi vùng tính một lần."};
	private static final String[] QUA = {"nl:tro_canh", "nl:dong_an", "nl:trang_su"};
	static int[] moc(String s) { return Arrays.stream(s.split(",")).mapToInt(x -> Integer.parseInt(x.trim())).toArray(); }
	static int buoc(long dem, int[] moc) { return (int) Arrays.stream(moc).filter(m -> dem >= m).count(); } // số bước đã xong
	static boolean duPham(int cap, int bac, int mocCap, int mocBac) { return cap >= mocCap || bac >= mocBac; }
	static boolean sanDuoc(boolean toi, boolean ngoaiTroi, boolean loaiLa) { return loaiLa || toi && ngoaiTroi; }
	@Override public void mo(KhungCoChe k) {
		int mocCap = k.nguyen("moc_cap", 15), mocBac = k.nguyen("moc_bac", 3), chuoc = k.nguyen("chuoc_cap", 8), tran = k.nguyen("tran_gio", 30);
		int[][] moc = {moc(k.chu("moc_bao_ho", "10,25,50")), moc(k.chu("moc_san_duoi", "15,40,80")), moc(k.chu("moc_tri_thuc", "3,6,9"))};
		int[] soQua = {k.nguyen("qua1", 12), k.nguyen("qua2", 3), k.nguyen("qua3", 4)};
		String the = k.khoa("the"), dem = k.khoa("dem"), moK = k.khoa("mo"), vung = k.khoa("vung"), da = k.khoa("da"); // the: 1..3, 0 là chưa thề
		k.haQuai((p, e, nguon) -> {
			int t = (int) HoSo.docSo(p, the) - 1;
			if (t < 0 || t > 1 || !CcXuongGiaCongTheoGio.laDich(e) || Guc.dangGuc(p)) return;
			if (t == 0 ? !canCheCho(p) : !sanDuoc(e.level().isDarkOutside(), e.level().canSeeSky(e.blockPosition()), !Noi.quai.ma(e).isEmpty())) return;
			long n = HoSo.docSo(p, dem);
			if (buoc(n, moc[t]) >= moc[t].length || k.tranGio(p, "viec", 1, tran) == 0) return;
			tien(k, p, t, n + 1, moc[t], soQua, dem, da);
		});
		k.moiNguoi(100, p -> {
			if (HoSo.docSo(p, moK) == 0 && duPham(p.experienceLevel, Noi.bac.bac(p), mocCap, mocBac)) {
				HoSo.ghiSo(p, moK, 1); Chu.chat(p, "Bạn đã đủ phẩm để lập lời thề. Mở Sổ Thắp Đêm, trang " + k.ten() + " để chọn.", ChatFormatting.GOLD);
			}
			if (HoSo.docSo(p, the) != 3) return;
			long cu = HoSo.docSo(p, vung), moi = cu | 1L << Math.max(0, Vung.TAT.indexOf(Vung.cua(p.level(), p.blockPosition())));
			if (moi == cu) return; HoSo.ghiSo(p, vung, moi);
			tien(k, p, 2, Long.bitCount(moi), moc[2], soQua, dem, da);
		});
		k.trang("minecraft:writable_book", (p, man) -> {
			int t = (int) HoSo.docSo(p, the) - 1;
			int han = k.nho(p, "hoi", () -> 0); boolean hoiLai = Nhip2.tick() < han; // lời hỏi lại chỉ sống nửa phút
			if (t < 0 && HoSo.docSo(p, moK) == 0) man.them(Khoi.dong("Chưa đủ phẩm: cần cấp kinh nghiệm " + mocCap + " hoặc món lò rèn bậc " + mocBac + "."));
			else if (t < 0) for (int i = 0; i < 3; i++) man.them(Khoi.the(TEN[i] + ". " + VIEC[i] + " Ba mốc: " + Arrays.toString(moc[i]).replaceAll("[\\[\\]]", "") + ".").nut("the:" + i, "Thề " + TEN[i].toLowerCase(java.util.Locale.ROOT)));
			else {
				long n = HoSo.docSo(p, dem); int b = buoc(n, moc[t]);
				man.them(Khoi.dong("Đang giữ lời thề " + TEN[t] + ". " + VIEC[t]).mau("gold"));
				man.them(b >= moc[t].length ? Khoi.dong("Chuỗi việc đã trọn, danh xưng của bạn: " + DANH[t] + ".").mau("green")
					: Khoi.thanh("Bước " + (b + 1) + "/" + moc[t].length + ": " + n + "/" + moc[t][b], (double) n / moc[t][b]));
				man.them(Khoi.dong("Đổi lời thề tốn " + chuoc + " cấp kinh nghiệm, việc đang làm dở tính lại từ đầu, thưởng bước đã nhận không nhận lại. Bạn đang có " + p.experienceLevel + " cấp.").mau("gray"));
				man.nut(hoiLai ? "chuoc_that" : "chuoc", hoiLai ? "Chắc chắn đổi (" + chuoc + " cấp)" : "Chuộc lời thề");
			}
		}, (p, nut) -> {
			long t = HoSo.docSo(p, the);
			int han = k.nho(p, "hoi", () -> 0); boolean hoiLai = Nhip2.tick() < han; k.quen(p, "hoi");
			if (t == 0 && HoSo.docSo(p, moK) == 1 && nut.matches("the:[0-2]") && !Guc.dangGuc(p)) {
				HoSo.ghiSo(p, the, nut.charAt(4) - '0' + 1);
				Chu.chat(p, "Bạn đã lập lời thề " + TEN[nut.charAt(4) - '0'] + ".", ChatFormatting.GOLD);
			} else if (t > 0 && nut.equals("chuoc")) k.nho(p, "hoi", () -> Nhip2.tick() + 600);
			else if (t > 0 && nut.equals("chuoc_that") && hoiLai) {
				if (p.experienceLevel < chuoc) k.nhanh(p, "Cần đủ " + chuoc + " cấp kinh nghiệm để chuộc lời thề.", ChatFormatting.YELLOW);
				else {
					p.giveExperienceLevels(-chuoc); for (String x : new String[] {the, dem, vung}) HoSo.ghiSo(p, x, 0);
				}
			}
			k.moTrang(p);
		});
	}
	/** Ghi số đếm mới và trả thưởng mọi bước vừa qua; mỗi bước của mỗi lời thề chỉ thưởng một lần. */
	private static void tien(KhungCoChe k, ServerPlayer p, int t, long n, int[] moc, int[] soQua, String dem, String da) {
		HoSo.ghiSo(p, dem, n);
		int b = buoc(n, moc); long tra = HoSo.docSo(p, da + t); // tra: số bước đã trả thưởng
		if (b < moc.length) k.nhanh(p, "Lời thề " + TEN[t] + ": " + n + "/" + moc[b], ChatFormatting.AQUA);
		for (long i = tra; i < Math.min(b, QUA.length); i++) {
			k.qua(p, QUA[(int) i], soQua[(int) i]);
			Chu.chat(p, "Xong bước " + (i + 1) + " của lời thề " + TEN[t] + (i + 1 == moc.length ? ", từ nay bạn là " + DANH[t] + "." : "."), ChatFormatting.GOLD);
		}
		if (b > tra) HoSo.ghiSo(p, da + t, b);
	}
	private static boolean canCheCho(ServerPlayer p) {
		return !p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(12), x -> x != p && x.isAlive()
			&& (x instanceof AbstractVillager || x instanceof IronGolem || x instanceof ServerPlayer q && !q.isSpectator() || x instanceof TamableAnimal a && a.isOwnedBy(p))).isEmpty();
	}
}
