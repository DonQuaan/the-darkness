package dq2coche;

import dq2nen.*;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.List;
import java.util.SplittableRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Cây lạ theo thổ nhưỡng: bốn giống cây ruộng, mỗi thế giới có một công thức ẩn gồm lớp đất dưới ruộng, tầng cao và cây bạn mọc sát bên.
 * Gặt cây chín thì biết đúng mấy điều kiện; đúng đủ ba mới có thể ra quả lạ, có trần xui và trần mỗi giờ chơi.
 */
public final class CcCayLaTheoThoNhuong implements CoChe {
	static final List<String> GIONG = List.of("wheat", "carrots", "potatoes", "beetroots");
	static final List<String> NEN = List.of("dirt", "clay", "sand", "gravel", "stone", "moss_block");
	private static final String[] TEN = {"Lúa mì", "Cà rốt", "Khoai tây", "Củ dền"};
	private static final String[] HINH = {"minecraft:wheat", "minecraft:carrot", "minecraft:potato", "minecraft:beetroot"};
	private static final String[] TEN_NEN = {"đất thường", "đất sét", "cát", "sỏi", "đá", "khối rêu"};
	private static final String[] TEN_TANG = {"tầng thấp (dưới y 64)", "tầng giữa (y 64 đến 99)", "tầng cao (từ y 100)"};

	/** Công thức của một giống trong thế giới này: {lớp đất, tầng, cây bạn}. Cùng hạt thế giới thì luôn như nhau, cây bạn luôn là giống khác. */
	static int[] congThuc(long hat, int giong) {
		SplittableRandom r = new SplittableRandom(hat * 31 + giong);
		return new int[] {r.nextInt(NEN.size()), r.nextInt(TEN_TANG.length), (giong + 1 + r.nextInt(GIONG.size() - 1)) % GIONG.size()};
	}

	static int tang(int y) { return y < 64 ? 0 : y < 100 ? 1 : 2; }

	/** Số điều kiện đúng (0 tới 3). nen: chỉ số trong NEN, -1 nếu đất lạ; ban: mặt nạ bit các giống đang mọc sát bên. */
	static int soDung(int[] ct, int nen, int tang, int ban) {
		return (nen == ct[0] ? 1 : 0) + (tang == ct[1] ? 1 : 0) + ((ban >> ct[2] & 1) != 0 ? 1 : 0);
	}

	@Override
	public void mo(KhungCoChe k) {
		double tiLe = k.so("ti_le", 0.25);
		int chac = k.nguyen("chac", 5), tran = k.nguyen("tran_gio", 8), kn = k.nguyen("kinh_nghiem", 5);
		String qua = k.chu("qua", "minecraft:golden_carrot");
		k.phaKhoi((p, o, cu) -> {
			int g = ten(GIONG, cu);
			if (g < 0 || !(cu.getBlock() instanceof CropBlock c) || !c.isMaxAge(cu)) return;
			ServerLevel w = (ServerLevel) p.level();
			int ban = 0;
			for (Direction h : Direction.Plane.HORIZONTAL) {
				int b = ten(GIONG, w.getBlockState(o.relative(h)));
				if (b >= 0) ban |= 1 << b;
			}
			int d = soDung(congThuc(w.getSeed(), g), ten(NEN, w.getBlockState(o.below(2))), tang(o.getY()), ban); // cây, ruộng, rồi tới lớp đất dưới ruộng
			String nhat = k.khoa("nhat." + GIONG.get(g));
			if (d > HoSo.docSo(p, nhat)) {
				HoSo.ghiSo(p, nhat, d);
				if (d == 3) Chu.chat(p, "Bạn đã tìm ra công thức của " + TEN[g] + "! Xem lại trong Sổ Thắp Đêm.", ChatFormatting.GOLD);
			}
			if (d < 3) k.nhanh(p, TEN[g] + " lạ: chỗ trồng này đúng " + d + "/3 điều kiện", ChatFormatting.GRAY);
			else ra(k, p, g, tiLe, chac, tran, kn, qua);
		});
		k.trang("minecraft:wheat_seeds", (p, man) -> {
			man.them(Khoi.dong("Mỗi giống hợp một lớp đất dưới ruộng, một tầng cao và một cây bạn trồng sát bên. Gặt cây chín để đo."));
			for (int g = 0; g < GIONG.size(); g++) {
				long d = HoSo.docSo(p, k.khoa("nhat." + GIONG.get(g)));
				int[] ct = congThuc(((ServerLevel) p.level()).getSeed(), g);
				String chu = d >= 3 ? TEN[g] + ": " + TEN_NEN[ct[0]] + " dưới ruộng, " + TEN_TANG[ct[1]] + ", cạnh " + TEN[ct[2]] : TEN[g] + ": đúng nhiều nhất " + d + "/3";
				man.them(Khoi.muc(chu).mon(HINH[g]));
			}
		}, (p, nut) -> {});
	}

	/** Chỗ trồng đã đúng cả ba: rút quả lạ. */
	private static void ra(KhungCoChe k, ServerPlayer p, int g, double tiLe, int chac, int tran, int kn, String qua) {
		String truot = k.khoa("truot." + GIONG.get(g));
		long da = HoSo.docSo(p, truot);
		boolean trung = Mon2.trung(p.getRandom().nextDouble(), tiLe, da, chac);
		HoSo.ghiSo(p, truot, trung ? 0 : da + 1);
		if (!trung) {
			k.nhanh(p, TEN[g] + " đúng cả 3 điều kiện, lần này chưa ra quả lạ", ChatFormatting.GRAY);
			return;
		}
		if (k.tranGio(p, "qua", 1, tran) == 0) {
			k.nhanh(p, "Ruộng đã cho đủ quả lạ trong giờ chơi này", ChatFormatting.GRAY);
			return;
		}
		k.qua(p, qua, 1);
		p.giveExperiencePoints(kn);
	}
	private static int ten(List<String> ds, BlockState s) { return ds.indexOf(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath()); }
}
