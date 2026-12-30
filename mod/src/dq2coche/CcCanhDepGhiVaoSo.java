package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/** Cảnh đẹp ghi vào sổ: đứng yên ở nơi đã tìm ra đủ lâu thì ghi vào sổ; đủ bộ của một vùng được màu hạt và khung tên. */
public final class CcCanhDepGhiVaoSo implements CoChe {
	private static final class Cho { String ma; BoundingBox hop; Vec3 vi; int giay; }

	@Override
	public void mo(KhungCoChe k) {
		int can = k.nguyen("giay", 20), bo = k.nguyen("bo", 5), thuong = k.nguyen("thuong", 8), tran = k.nguyen("tran_gio", 40);
		// nhớ chỗ đứng cả khi công tắc đang tắt: bật lên giữa chừng thì người đang ở trong không phải ra rồi vào lại
		Noi.VAO_CONG_TRINH.add((p, ma, hop, quay, khoa) -> {
			Cho c = k.nho(p, "cho", Cho::new);
			c.ma = ma; c.hop = hop; c.vi = null; c.giay = 0;
		});
		// quên ngay, không hẹn sang tick sau: lúc thoát game mà hẹn thì trí nhớ của người đã đi bị dựng lại
		Noi.RA_CONG_TRINH.add((p, ma, hop, quay, khoa) -> k.quen(p, "cho"));
		k.moiNguoi(20, p -> {
			Cho c = k.nho(p, "cho", Cho::new);
			if (c.hop == null || !c.hop.isInside(p.blockPosition()) || HoSo.docSo(p, Mon2.khoa("diachi." + c.ma)) <= 0 || HoSo.docSo(p, khoaVe(k, c.ma)) > 0) return;
			Vec3 vi = p.position();
			boolean yen = c.vi != null && vi.distanceToSqr(c.vi) < 0.25 && Nhip2.tuGiaoChien(p) >= 200 && !Guc.dangGuc(p);
			c.vi = vi;
			c.giay = dem(c.giay, yen);
			if (c.giay >= can) ghi(k, p, c.ma, bo, thuong, tran);
			else if (yen) k.nhanh(p, "Đang ngắm " + ten(c.ma) + ", đứng yên thêm " + (can - c.giay) + " giây nữa.", ChatFormatting.AQUA);
		});
		k.moiNguoi(40, p -> TrangCanhDep.hat(k, p));
		k.moiNguoi(200, p -> TrangCanhDep.gan(p, HoSo.docChu(p, k.khoa("khung"))));
		// tắt công tắc giữa chừng thì gỡ khung, hồ sơ giữ nguyên
		Nhip2.moiNguoi(200, p -> { if (!k.bat()) TrangCanhDep.gan(p, ""); });
		k.trang("minecraft:spyglass", (p, man) -> TrangCanhDep.ve(k, p, man, can, bo), (p, nut) -> { TrangCanhDep.bam(k, p, nut); k.moTrang(p); });
	}

	private static void ghi(KhungCoChe k, ServerPlayer p, String ma, int bo, int thuong, int tran) {
		HoSo.ghiSo(p, khoaVe(k, ma), 1);
		Chu.chat(p, "Bạn ghi " + ten(ma) + " vào sổ cảnh đẹp.", ChatFormatting.GOLD);
		int duoc = k.tranGio(p, "thuong", thuong, tran);
		if (duoc > 0) k.qua(p, "nl:tro_canh", duoc);
		String v = Json2.chu(Kho2.tatCa("congtrinh").getOrDefault(ma, new JsonObject()), "vung", "");
		List<String> ds = cuaVung(Kho2.tatCa("congtrinh"), v);
		if (Vung.TAT.contains(v) && duBo(daGhi(k, p, ds), ds.size(), bo) && HoSo.docSo(p, k.khoa("bo." + v)) == 0) {
			HoSo.ghiSo(p, k.khoa("bo." + v), 1);
			Chu.chat(p, "Đủ bộ cảnh " + Vung.ten(v) + ": mở màu hạt và khung tên, chọn ở trang " + k.ten() + " trong Sổ.", ChatFormatting.GREEN);
		}
	}

	static int daGhi(KhungCoChe k, ServerPlayer p, List<String> ds) { return (int) ds.stream().filter(ma -> HoSo.docSo(p, khoaVe(k, ma)) > 0).count(); }

	private static String khoaVe(KhungCoChe k, String ma) { return Mon2.khoa(k.khoa("ve." + ma)); }

	private static String ten(String ma) { return Json2.chu(Kho2.tatCa("congtrinh").getOrDefault(ma, new JsonObject()), "ten", ma); }

	static List<String> cuaVung(Map<String, JsonObject> ct, String vung) {
		return ct.entrySet().stream().filter(e -> !Json2.co(e.getValue(), "nhap", false) && Json2.chu(e.getValue(), "vung", "").equals(vung)).map(Map.Entry::getKey).toList();
	}

	static int dem(int giay, boolean yen) { return yen ? giay + 1 : 0; }

	static int canBo(int tong, int bo) { return Math.max(1, Math.min(tong, bo)); }

	static boolean duBo(int ghi, int tong, int bo) { return tong > 0 && ghi >= canBo(tong, bo); }
}

/** Trang trong Sổ, màu hạt và khung tên. Không tin mã nút: kiểm lại bộ đã đủ. */
final class TrangCanhDep {
	private static final String DOI = "cc195_";
	private static final String VUONG_DOI = "Bạn đang đeo danh hiệu hoặc ở đội khác nên khung chưa hiện. Cởi ra thì khung tự gắn sau ít giây.";
	/** Màu của từng vùng, đúng thứ tự Vung.TAT. */
	private static final int[] MAU = {0x3FC8C0, 0x2E6BD9, 0xC8913F, 0xE5482D, 0xA8E4FF, 0xB6A77A, 0x57A84B, 0xE8C65A, 0xD9D2FF, 0xB45BE0, 0x8FD0FF, 0xD97B3A, 0x8C9C8C};

	static void hat(KhungCoChe k, ServerPlayer p) {
		int i = Vung.TAT.indexOf(HoSo.docChu(p, k.khoa("hat")));
		if (i >= 0 && !p.isInvisible()) p.level().sendParticles(new DustParticleOptions(MAU[i], 0.8f), p.getX(), p.getY() + 2.1, p.getZ(), 3, 0.3, 0.08, 0.3, 0);
	}

	static void ve(KhungCoChe k, ServerPlayer p, Man man, int can, int bo) {
		man.them(Khoi.dong("Đứng yên " + can + " giây trong một công trình đã tìm ra là ghi được cảnh. Đủ " + bo + " cảnh cùng vùng (vùng ít nơi thì đủ hết) được màu hạt và khung tên."));
		String hat = HoSo.docChu(p, k.khoa("hat")), khung = HoSo.docChu(p, k.khoa("khung"));
		if (!hat.isEmpty() || !khung.isEmpty()) man.them(Khoi.the("Đang đeo hạt: " + (hat.isEmpty() ? "không" : Vung.ten(hat)) + ", khung: " + (khung.isEmpty() ? "không" : Vung.ten(khung))).mau("gold"));
		if (!khung.isEmpty() && doiKhac(p)) man.them(Khoi.dong(VUONG_DOI).mau("gray"));
		for (String v : Vung.TAT) {
			List<String> ds = CcCanhDepGhiVaoSo.cuaVung(Kho2.tatCa("congtrinh"), v);
			if (ds.isEmpty()) continue;
			int dich = CcCanhDepGhiVaoSo.canBo(ds.size(), bo), n = Math.min(dich, CcCanhDepGhiVaoSo.daGhi(k, p, ds));
			Khoi x = Khoi.thanh(Vung.ten(v) + " " + n + "/" + dich, (double) n / dich);
			if (HoSo.docSo(p, k.khoa("bo." + v)) > 0) x.nut("hat:" + v, "Đeo hạt").nut("khung:" + v, "Đeo khung");
			man.them(x);
		}
		man.nut("coi", "Cởi hạt và khung");
	}

	static void bam(KhungCoChe k, ServerPlayer p, String nut) {
		String[] a = nut.split(":");
		if (nut.equals("coi")) {
			HoSo.ghiChu(p, k.khoa("hat"), "");
			HoSo.ghiChu(p, k.khoa("khung"), "");
			gan(p, "");
		} else if (a.length == 2 && (a[0].equals("hat") || a[0].equals("khung")) && Vung.TAT.contains(a[1]) && HoSo.docSo(p, k.khoa("bo." + a[1])) > 0) {
			HoSo.ghiChu(p, k.khoa(a[0]), a[1]);
			if (a[0].equals("khung")) {
				gan(p, a[1]);
				if (doiKhac(p)) Chu.chat(p, VUONG_DOI, ChatFormatting.YELLOW);
			}
		}
	}

	/** Đang đeo danh hiệu hay ở đội khác thì khung không gắn được. */
	private static boolean doiKhac(ServerPlayer p) {
		PlayerTeam doi = p.level().getScoreboard().getPlayersTeam(p.getScoreboardName());
		return doi != null && !doi.getName().startsWith(DOI);
	}

	/** Đưa vào đội mang khung của vùng; mã lạ thì rời đội của mình. Đội của hệ khác không đụng. */
	static void gan(ServerPlayer p, String v) {
		Scoreboard sb = p.level().getScoreboard();
		String ten = p.getScoreboardName();
		PlayerTeam cu = sb.getPlayersTeam(ten);
		if (cu != null && !cu.getName().startsWith(DOI)) return;
		int i = Vung.TAT.indexOf(v);
		if (i < 0) {
			if (cu != null) sb.removePlayerFromTeam(ten, cu);
			return;
		}
		PlayerTeam doi = sb.getPlayerTeam(DOI + v);
		if (doi == null) {
			doi = sb.addPlayerTeam(DOI + v);
			doi.setPlayerPrefix(Component.literal("« ").withStyle(x -> x.withColor(MAU[i])));
			doi.setPlayerSuffix(Component.literal(" » " + Vung.ten(v)).withStyle(x -> x.withColor(MAU[i])));
		}
		if (cu != doi) sb.addPlayerToTeam(ten, doi);
	}
}
