package quantri;

import dqchung.CongTac;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;

/** Tự kiểm khoá tên quản trị. Chỉ có trên server thử: lệnh console quantri-tukiem-khoaten, kết quả ở log, dòng [TuKiem]. */
final class TuKiemKhoaTen {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static int dat;
	private static int hong;

	private TuKiemKhoaTen() {}

	static void dangKy() {
		if (!BAT) return;
		CommandRegistrationCallback.EVENT.register((d, ctx, env) -> d.register(Commands.literal("quantri-tukiem-khoaten")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null) return 0; // chỉ console
				try {
					chay(c.getSource().getServer());
				} catch (Exception e) {
					hong++;
					Bridge.LOG.error("[TuKiem] HONG khoa ten: nem loi", e);
				}
				c.getSource().sendSuccess(() -> Component.literal("khoa ten: " + dat + " dat, " + hong + " hong"), false);
				return 1;
			})));
	}

	private static void chay(MinecraftServer s) throws Exception {
		dat = hong = 0;
		PlayerList ds = s.getPlayerList();
		NameAndId ai = NameAndId.createOffline("KiemKhoa"), thuong = NameAndId.createOffline("kiemkhoa");
		Path tepThat = KhoaTen.tep, tep = Files.createTempDirectory("khoaten").resolve("khoa-ten.json");
		Map<String, String> ganThat = KhoaTen.gan;
		boolean batThat = CongTac.bat("khoaten");
		try {
			CongTac.dat("khoaten", true);
			KhoaTen.mo(tep);
			KeyPair may1 = KeyPairGenerator.getInstance("Ed25519").generateKeyPair(), may2 = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
			byte[] thu = new byte[32], khac = {1, 2, 3};
			String k1 = KhoaTen.khoaCua("KiemKhoa", thu, ky(may1, "KiemKhoa", thu)), k2 = KhoaTen.khoaCua("kiemKHOA", thu, ky(may2, "KiemKhoa", thu));
			kiem("chu ky dung thi ra khoa cong khai", !k1.isEmpty() && !k2.isEmpty() && !k1.equals(k2), "");
			kiem("chu ky sai, ten khac, tra loi rac thi khong co khoa", (KhoaTen.khoaCua("KiemKhoa", thu, ky(may1, "KiemKhoa", khac)) + KhoaTen.khoaCua("KiemKhoa2", thu, ky(may1, "KiemKhoa", thu))
				+ KhoaTen.khoaCua("KiemKhoa", thu, "") + KhoaTen.khoaCua("KiemKhoa", thu, "@@@ @@@") + KhoaTen.khoaCua("KiemKhoa", thu, "AAAA AAAA")).isEmpty(), "");

			// chưa gắn máy: vào được, quyền treo, duyệt xong là có quyền ngay
			KhoaTen.DANG_CHOI.put(ai.id(), k1);
			kiem("chua op thi khong treo gi, khong co trang thai may", KhoaTen.trangThai(ds, ai) == null && !ds.isOp(ai), "");
			ds.op(ai);
			kiem("op chua gan may van vao duoc, ke ca khong co khoa", KhoaTen.tuChoi(ds, "KiemKhoa", k1) == null && KhoaTen.tuChoi(ds, "KiemKhoa", "") == null, "");
			kiem("dang choi ma chua xac nhan thi treo quyen", !ds.isOp(ai) && muc(s, ai) == PermissionLevel.ALL && "cho".equals(KhoaTen.trangThai(ds, ai)), muc(s, ai));
			KhoaTen.DANG_CHOI.put(ai.id(), "");
			kiem("khong co mod moi: treo quyen, khong co may de xac nhan", !ds.isOp(ai) && "chua".equals(KhoaTen.trangThai(ds, ai)), "");
			KhoaTen.DANG_CHOI.put(ai.id(), k1);
			KhoaTen.doi("KiemKhoa", k1);
			kiem("gan may thi co quyen ngay", ds.isOp(ai) && muc(s, ai) != PermissionLevel.ALL && "gan".equals(KhoaTen.trangThai(ds, ai)) && Files.readString(tep).contains("kiemkhoa"), muc(s, ai));

			// đã gắn máy: máy khác bị chặn, kể cả viết hoa thường khác
			kiem("dung may thi vao lai duoc", KhoaTen.tuChoi(ds, "KiemKhoa", k1) == null, "");
			kiem("may khac bi chan, ke ca doi hoa thuong", KhoaTen.KHAC_MAY.equals(KhoaTen.tuChoi(ds, "KiemKhoa", k2)) && KhoaTen.KHAC_MAY.equals(KhoaTen.tuChoi(ds, "kiemKHOA", k2)), "");
			kiem("khong co mod moi bi chan", KhoaTen.MAT_GOI.equals(KhoaTen.tuChoi(ds, "KiemKhoa", "")), "");
			kiem("ten khac khong bi gi", KhoaTen.tuChoi(ds, "KiemKhoa2", "") == null, "");
			CongTac.dat("khoaten", false);
			KhoaTen.DANG_CHOI.put(ai.id(), "");
			kiem("tat cong tac thi op dung quyen nhu thuong", ds.isOp(ai) && KhoaTen.trangThai(ds, ai) == null, "");
			CongTac.dat("khoaten", true);
			kiem("bat lai thi treo", !ds.isOp(ai), "");
			KhoaTen.ra(ds, ai);
			kiem("vua thoat: lenh con xep hang khong duoc co quyen op", !ds.isOp(ai) && KhoaTen.laOp(ds, ai) && muc(s, ai) == PermissionLevel.ALL, muc(s, ai));
			KhoaTen.DANG_CHOI.put(ai.id(), k2);
			KhoaTen.doi("KiemKhoa", null);
			String cho = KhoaTen.maCho(ds, ai);
			kiem("ma may 6 ky tu, moi may mot ma, het cho thi khong con ma", cho != null && cho.matches("[0-9A-F]{6}") && !cho.equals(KhoaTen.ma(k1)), cho);
			KhoaTen.doi("KiemKhoa", k2);
			kiem("da gan thi khong hien ma", KhoaTen.maCho(ds, ai) == null, "");
			KhoaTen.DANG_CHOI.remove(ai.id());

			// gỡ op, mục op viết thường
			ds.op(thuong);
			ds.deop(ai);
			kiem("go op thi go moi muc cung ten va quen may", !KhoaTen.laOp(ds, ai) && !KhoaTen.laOp(ds, thuong) && !KhoaTen.gan.containsKey("kiemkhoa") && !Files.readString(tep).contains("kiemkhoa"), "");
			kiem("ten chua tung vao thi giu nguyen", KhoaTen.dungTen(ds, List.of(thuong)).equals(List.of(thuong)), "");
			KhoaTen.DANG_CHOI.put(ai.id(), k2);
			KhoaTen.traoQuyen(ai);
			ds.op(ai);
			kiem("trao quyen luc dang choi thi xac nhan luon may do", ds.isOp(ai) && k2.equals(KhoaTen.gan.get("kiemkhoa")), "");

			KhoaTen.mo(tep);
			kiem("doc lai tu tep", k2.equals(KhoaTen.gan.get("kiemkhoa")), "");
			Files.writeString(tep, "{hong");
			KhoaTen.mo(tep);
			kiem("tep hong thi doi ten .hong, op treo quyen chu khong bi chan", KhoaTen.gan.isEmpty() && Files.exists(tep.resolveSibling("khoa-ten.json.hong")) && !ds.isOp(ai) && KhoaTen.tuChoi(ds, "KiemKhoa", k1) == null, "");
		} finally {
			KhoaTen.DANG_CHOI.remove(ai.id());
			ds.deop(ai);
			ds.deop(thuong);
			KhoaTen.tep = tepThat;
			KhoaTen.gan = ganThat;
			CongTac.dat("khoaten", batThat);
			for (String f : List.of("khoa-ten.json", "khoa-ten.json.hong")) Files.deleteIfExists(tep.resolveSibling(f));
			Files.deleteIfExists(tep.getParent());
		}
		Bridge.LOG.info("[TuKiem] XONG khoa ten: {} dat, {} HONG", dat, hong);
	}

	private static PermissionLevel muc(MinecraftServer s, NameAndId ai) {
		return s.getProfilePermissions(ai).level();
	}

	private static String ky(KeyPair may, String ten, byte[] thu) throws Exception {
		Signature s = Signature.getInstance("Ed25519");
		s.initSign(may.getPrivate());
		s.update(KhoaTen.duLieuKy(ten, thu));
		Base64.Encoder b = Base64.getEncoder();
		return b.encodeToString(may.getPublic().getEncoded()) + " " + b.encodeToString(s.sign());
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		Bridge.LOG.info("[TuKiem] {} {}: {}", ok ? "DAT " : "HONG", ten, thay);
	}
}
