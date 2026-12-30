package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dq2nen.He;
import dq2nen.Kho2;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Quay mặt: nhìn vào mắt thì trúng, nhìn đi chỗ khác thì yên, ở mọi mức tham số và mọi chỗ đứng quanh boss. */
public class ThuQuayMat {
	/** Mắt người cao 1,62; mắt boss treo cao chừng này so với sàn. */
	private static final double MAT_NGUOI = 1.62;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "quay_mat");
		LuotChieu mac = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\"}").getAsJsonObject(), He.cua("tro"));

		for (String muc : new String[] {"tu", "mac", "den"}) {
			double goc = khai.getAsJsonObject("so").getAsJsonObject("goc").get(muc).getAsDouble();
			boolean thang = true, trongGoc = true, ngoaiGoc = true, quayLung = true, cui = true;
			// đứng cách boss từ sát chân tới xa, mắt boss từ thấp tới rất cao
			for (double xa : new double[] {0, 1, 3, 8, 20}) for (double caoMat : new double[] {2.5, 4.7, 9}) for (int huong = 0; huong < 360; huong += 45) {
				double g = Math.toRadians(huong);
				Vec3 toi = new Vec3(Math.cos(g) * xa, caoMat - MAT_NGUOI, Math.sin(g) * xa);
				thang &= MdQuayMat.trung(toi.normalize(), toi, goc);
				trongGoc &= MdQuayMat.trung(lech(toi, goc - 1), toi, goc);
				ngoaiGoc &= !MdQuayMat.trung(lech(toi, goc + 1), toi, goc);
				// quay lưng lại, mắt nhìn ngang: thoát ở mọi chỗ đứng, kể cả ngay dưới chân nó
				quayLung &= !MdQuayMat.trung(new Vec3(-Math.cos(g), 0, -Math.sin(g)), toi, goc);
				cui &= !MdQuayMat.trung(new Vec3(0, -1, 0), toi, goc);
			}
			Kiem.dung(muc + ": nhin thang vao mat thi trung", thang, goc);
			Kiem.dung(muc + ": lech it hon goc thi trung", trongGoc, goc);
			Kiem.dung(muc + ": lech qua goc thi yen", ngoaiGoc, goc);
			Kiem.dung(muc + ": quay lung thi yen", quayLung, goc);
			Kiem.dung(muc + ": cui nhin dat thi yen", cui, goc);

			// ngang người, không tính độ cao: quay đầu sang bên quá góc là đủ
			Vec3 truoc = new Vec3(0, 0, 10);
			Kiem.dung(muc + ": quay dau qua goc thi yen", !MdQuayMat.trung(ngang(goc + 2), truoc, goc) && !MdQuayMat.trung(ngang(-goc - 2), truoc, goc), goc);
			Kiem.dung(muc + ": liec chua du thi trung", MdQuayMat.trung(ngang(goc - 2), truoc, goc) && MdQuayMat.trung(ngang(2 - goc), truoc, goc), goc);

			int lau = (int) khai.getAsJsonObject("so").getAsJsonObject("lau").get(muc).getAsDouble();
			int lan = 0, cuoi = -1;
			for (int k = -60; k < 100; k++) if (MdQuayMat.xet(k, lau)) {
				lan++;
				cuoi = k;
			}
			Kiem.dung(muc + ": xet dung 5 tick mot lan trong luc mat mo", lan == (lau + 4) / 5 && cuoi < lau && MdQuayMat.xet(0, lau) && !MdQuayMat.xet(-5, lau), lan + " lan / " + lau);
		}

		Kiem.dung("vec to rong thi khong trung", !MdQuayMat.trung(Vec3.ZERO, new Vec3(0, 1, 0), 60) && !MdQuayMat.trung(new Vec3(0, 1, 0), Vec3.ZERO, 60), 0);
		Kiem.dung("do dai vec to khong doi ket qua", MdQuayMat.trung(new Vec3(0, 0, 9), new Vec3(0.5, 0, 0.5), 60), 45);

		boolean dan = true;
		for (int i = 1; i < mac.bao; i++) dan &= MdQuayMat.nac(i, mac.bao) >= MdQuayMat.nac(i - 1, mac.bao) && MdQuayMat.nac(i, mac.bao) < MdQuayMat.nac(mac.bao, mac.bao);
		Kiem.dung("mat he dan, chi mo han khi het bao", dan && MdQuayMat.nac(0, mac.bao) == 0, MdQuayMat.nac(mac.bao, mac.bao));
		Kiem.dung("bao du lau de quay mat", mac.bao >= 24 && mac.st > 0, mac.bao);

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":11,\"bao\":44,\"so\":{\"goc\":200,\"lau\":1}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung, tham so ep vao khoang", l.st == 11 && l.bao == 44 && l.p.so("goc") == 80 && l.p.nguyen("lau") == 10, l.p.so("goc") + " " + l.p.nguyen("lau"));

		// con mắt: chuỗi dựng vật trưng bày đọc được ở mọi độ hé
		for (double he : new double[] {0.08, 1}) {
			try {
				CompoundTag nbt = TagParser.parseCompoundFully(MdQuayMat.snbt(3.2, he));
				Kiem.dung("mat he " + he + ": snbt doc duoc, quay ve nguoi nhin", nbt.getStringOr("billboard", "").equals("center") && nbt.contains("item"), nbt.getStringOr("billboard", ""));
			} catch (CommandSyntaxException e) {
				Kiem.dung("mat he " + he + ": snbt doc duoc", false, e.getMessage());
			}
		}
		// ca biên: không có thời gian mở hay thời gian báo thì không xét, không chia cho 0
		Kiem.dung("lau 0 hoac am thi khong xet", !MdQuayMat.xet(0, 0) && !MdQuayMat.xet(0, -10) && !MdQuayMat.xet(5, -10), 0);
		Kiem.dung("bao 0 thi mat mo hang ngay", MdQuayMat.nac(0, 0) == MdQuayMat.nac(mac.bao, mac.bao) && MdQuayMat.nac(1000, mac.bao) == MdQuayMat.nac(mac.bao, mac.bao), MdQuayMat.nac(0, 0));
		// luật che khuất xét theo hình nhìn của khối: đá che được, kính thì không
		Kiem.dung("da che duoc, kinh khong che", che(Blocks.STONE) && !che(Blocks.GLASS), che(Blocks.GLASS));
		Kiem.xong();
	}

	private static boolean che(Block khoi) {
		return !khoi.defaultBlockState().getVisualShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty()).isEmpty();
	}

	/** Hướng nhìn lệch doGoc so với hướng tới mắt. */
	private static Vec3 lech(Vec3 toi, double doGoc) {
		Vec3 a = toi.normalize();
		Vec3 ben = a.cross(Math.abs(a.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
		double g = Math.toRadians(doGoc);
		return a.scale(Math.cos(g)).add(ben.scale(Math.sin(g)));
	}

	/** Nhìn ngang, lệch doGoc so với hướng +z. */
	private static Vec3 ngang(double doGoc) {
		double g = Math.toRadians(doGoc);
		return new Vec3(Math.sin(g), 0, Math.cos(g));
	}
}
