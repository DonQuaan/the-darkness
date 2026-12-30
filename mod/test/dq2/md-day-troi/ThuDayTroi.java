package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Dây trói: chém đủ nhát thì không ăn đòn, không chém thì ăn; đứng yên vẫn với tới xích; một mình chém kịp; ở mọi mức tham số. */
public class ThuDayTroi {
	private static final String[] MUC = {"tu", "mac", "den"};
	/** Số tick để kiếm hồi đủ lực cho một nhát đầy (VatCham đòi 0,85). */
	private static final int HOI_KIEM = 11;

	public static void main(String[] a) throws CommandSyntaxException {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "day_troi");
		for (String mm : MUC) {
			int mau = so(khai, "mau", mm);
			for (String ml : MUC) {
				int lau = so(khai, "lau", ml);
				String y = "mau " + mm + ", lau " + ml;
				double du = 0, thieu = 0;
				for (int i = 0; i < mau; i++) du += VatCham.nhat(1);
				for (int i = 0; i < mau - 1; i++) thieu += VatCham.nhat(1);
				Kiem.dung(y + ": chem du thi khong trung", MdDayTroi.daDut(du, mau) && !MdDayTroi.trung(du, mau, lau, lau) && !MdDayTroi.trung(du, mau, lau * 3, lau), du);
				Kiem.dung(y + ": thieu mot nhat thi trung dung luc het han", !MdDayTroi.trung(thieu, mau, lau - 1, lau) && MdDayTroi.trung(thieu, mau, lau, lau), thieu);
				Kiem.dung(y + ": khong chem thi trung", MdDayTroi.trung(0, mau, lau, lau) && !MdDayTroi.trung(0, mau, 0, lau), lau);
				Kiem.dung(y + ": mot minh cam kiem chem kip", (mau - 1) * HOI_KIEM < lau, (mau - 1) * HOI_KIEM + " < " + lau);
			}
			double yeu = 0;
			int bam = 0;
			while (!MdDayTroi.daDut(yeu, mau)) {
				yeu += VatCham.nhat(0.3);
				bam++;
			}
			Kiem.dung("mau " + mm + ": bam lien tuc ton nhieu nhat hon nhung van dut", bam > mau && bam <= mau * 3, bam);
			Kiem.dung("mau " + mm + ": con lai dem dung", MdDayTroi.conLai(0, mau) == mau && MdDayTroi.conLai(1.35, mau) == mau - 1 && MdDayTroi.conLai(mau + 1, mau) == 0, mau);
		}

		// Khung nhận đòn: đứng yên nhìn thẳng là chém tới, quay đi hay cúi sâu thì uống thuốc không vướng
		Vec3 chan = new Vec3(10.5, 64, -3.5);
		for (int yaw = -180; yaw < 180; yaw += 15) {
			Vec3 day = MdDayTroi.khung(chan, yaw);
			AABB hop = new AABB(day.x - MdDayTroi.RONG / 2, day.y, day.z - MdDayTroi.RONG / 2, day.x + MdDayTroi.RONG / 2, day.y + MdDayTroi.CAO, day.z + MdDayTroi.RONG / 2);
			Vec3 mat = chan.add(0, 1.62, 0);
			Vec3 nhin = Vec3.directionFromRotation(0, yaw);
			Kiem.dung("yaw " + yaw + ": nhin thang thi trung xich", hop.clip(mat, mat.add(nhin.scale(3))).isPresent(), day);
			Kiem.dung("yaw " + yaw + ": quay lung hay cui sau thi khong vuong", hop.clip(mat, mat.subtract(nhin.scale(3))).isEmpty()
				&& hop.clip(mat, mat.add(Vec3.directionFromRotation(65, yaw).scale(3))).isEmpty() && !hop.contains(mat), day);
		}

		Vec3 g = MdDayTroi.giu(new Vec3(0.3, -0.5, -0.2));
		Kiem.dung("giu chan: het van toc ngang, van roi", g.x == 0 && g.z == 0 && g.y == -0.5, g);
		Kiem.dung("giu chan: khong bao gio day nguoi len", MdDayTroi.giu(new Vec3(0.1, 0.42, 0)).y == 0, MdDayTroi.giu(new Vec3(0.1, 0.42, 0)));
		Kiem.dung("dung yen hay nhay tai cho thi khong gui gi", !MdDayTroi.dangDiNgang(Vec3.ZERO) && !MdDayTroi.dangDiNgang(new Vec3(0, 0.42, 0))
			&& MdDayTroi.dangDiNgang(new Vec3(0, 0, -0.02)), "");
		for (int tre = 0; tre <= 10; tre++) {
			double[] chay = nhay(tre, true), tai = nhay(tre, false);
			Kiem.dung("tre " + tre + " tick: nhay luc dang chay khong bay len", chay[0] <= 1.26 && chay[1] == 0, chay[0] + " cao, con " + chay[1]);
			Kiem.dung("tre " + tre + " tick: nhay tai cho van nhay binh thuong", tai[0] > 1.2 && tai[0] <= 1.26 && tai[1] == 0, tai[0] + " cao, con " + tai[1]);
		}

		Kiem.dung("chuot phai khong tinh nhat, chem va ban thi tinh", MdDayTroi.nhatTinh(1, true) == 0 && MdDayTroi.nhatTinh(1, false) == 1
			&& MdDayTroi.nhatTinh(0.3, false) == VatCham.nhat(0.3), MdDayTroi.nhatTinh(1, true));

		for (int k = 0; k < MdDayTroi.MAT_XICH; k++) {
			Vec3 m = MdDayTroi.matXich(chan, 0.75, k);
			Vec3 doc = Vec3.directionFromRotation(0, MdDayTroi.yawMatXich(k));
			double tich = doc.x * (m.x - chan.x) + doc.z * (m.z - chan.z); // mắt xích dài theo trục x riêng, tức vuông góc với hướng yaw
			Kiem.dung("mat xich " + k + " nam tren vong, theo tiep tuyen", Math.abs(Math.hypot(m.x - chan.x, m.z - chan.z) - 0.75) < 1e-6 && Math.abs(Math.abs(tich) - 0.75) < 1e-4, m);
		}

		List<String> san = List.of("a", "b", "c", "d", "e");
		int soDen = so(khai, "so", "den");
		for (int lech = 0; lech < 5; lech++) {
			List<String> c = MdDayTroi.chon(san, "c", soDen, lech);
			Kiem.dung("lech " + lech + ": muc truoc, du nguoi, khong trung", c.getFirst().equals("c") && c.size() == soDen && new HashSet<>(c).size() == c.size(), c);
		}
		Kiem.dung("so tu thi chi muc", MdDayTroi.chon(san, "d", so(khai, "so", "tu"), 0).equals(List.of("d")), so(khai, "so", "tu"));
		Kiem.dung("mot minh thi chi mot", MdDayTroi.chon(List.of("a"), "a", soDen, 0).equals(List.of("a")), 1);
		Kiem.dung("khong muc, san vang thi thoi", MdDayTroi.chon(san, null, 2, 1).size() == 2 && MdDayTroi.chon(List.<String>of(), null, soDen, 0).isEmpty(), "");
		Kiem.dung("duoi 40 vat mot chieu", soDen * (MdDayTroi.MAT_XICH + 2) < 40, soDen * (MdDayTroi.MAT_XICH + 2));

		for (Direction.Axis truc : new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Y}) {
			String s = MdDayTroi.snbt(Blocks.IRON_CHAIN.defaultBlockState().setValue(BlockStateProperties.AXIS, truc), 0.85, 0x00FFAA);
			CompoundTag nbt = TagParser.parseCompoundFully(s);
			Kiem.dung("snbt xich " + truc + " doc duoc", nbt.contains("block_state") && nbt.contains("transformation") && s.contains("iron_chain"), s);
		}

		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":5.1,\"so\":{}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung mac dinh", l.st == 5.1 && l.bao >= 24 && l.p.nguyen("so") == so(khai, "so", "mac")
			&& l.p.nguyen("mau") == so(khai, "mau", "mac") && l.p.nguyen("lau") == so(khai, "lau", "mac"), l.bao);
		Kiem.dung("khuon tro dung lop", khai.get("lop").getAsString().equals(MdDayTroi.class.getName()), khai.get("lop"));
		Kiem.xong();
	}

	/**
	 * Mô phỏng một cú nhảy khi bị trói: máy người chơi tự tính chuyển động, server nhìn quãng vừa đi rồi cứ 2 tick gửi vận tốc mới,
	 * gói tới nơi sau tre tick. chay: đang giữ phím đi tới. Trả {độ cao nhất, độ cao sau 200 tick}.
	 */
	private static double[] nhay(int tre, boolean chay) {
		Vec3[] goi = new Vec3[256];
		double cao = 0, dinh = 0, vx = 0, vy = 0.42;
		for (int i = 0; i < 200; i++) {
			if (goi[i] != null) {
				vx = goi[i].x;
				vy = goi[i].y;
			}
			if (chay) vx += cao > 0 ? 0.02 : 0.1;
			double truoc = cao;
			cao = Math.max(0, cao + vy);
			dinh = Math.max(dinh, cao);
			Vec3 di = new Vec3(vx, cao - truoc, 0);
			if (i % 2 == 0 && MdDayTroi.dangDiNgang(di)) goi[i + tre + 1] = MdDayTroi.giu(di);
			vy = cao <= 0 ? -0.0784 : (vy - 0.08) * 0.98;
			vx *= cao <= 0 ? 0.546 : 0.91;
		}
		return new double[] {dinh, cao};
	}

	private static int so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsInt();
	}
}
