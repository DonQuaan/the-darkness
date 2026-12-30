package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dqchung.HoSo;
import dqchung.Khoi;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Mạch đất cạn và hồi: quặng quý thỉnh thoảng cho thêm một phần, đào dồn một vùng thì phần thêm thưa dần, để yên một thời gian thì đầy lại. */
public final class CcMachDatCanVaHoi implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int canh = Math.max(16, k.nguyen("canh", 64)), chac = k.nguyen("chac", 8), tran = k.nguyen("tran", 20);
		double hao = k.so("hao", 6), ngay = Math.max(0.5, k.so("ngay_hoi", 2)), tiLe = k.so("ti_le", 0.25);
		k.phaKhoi((p, o, cu) -> {
			String them = them(cu);
			if (them == null || p.isCreative() || !p.hasCorrectToolForDrops(cu)
				|| p.getMainHandItem().getEnchantments().keySet().stream().anyMatch(h -> h.is(Enchantments.SILK_TOUCH))) return;
			String vung = o(p.level().dimension().identifier().toString(), o.getX(), o.getZ(), canh);
			long nay = p.level().getServer().overworld().getGameTime();
			double muc = muc(k, vung, nay, ngay);
			String kh = Mon2.khoa(k.khoa("truot"));
			long truot = HoSo.docSo(p, kh);
			boolean trung = duoc(muc, p.getRandom().nextDouble(), tiLe, truot, chac);
			HoSo.ghiSo(p, kh, trung ? 0 : truot + 1);
			if (trung && k.tranGio(p, "them", 1, tran) > 0) k.qua(p, them, them.equals("minecraft:lapis_lazuli") || them.equals("minecraft:gold_nugget") ? 4 : 1);
			double con = sauDao(muc, hao);
			JsonArray a = new JsonArray();
			a.add(con);
			a.add(nay);
			so(k).add(vung, a);
			k.ghi();
			k.nhanh(p, con >= 50 ? "Mạch đất vùng này còn " + Math.round(con) + " %." : "Mạch đất vùng này còn " + Math.round(con) + " %, đi xa hơn " + canh + " khối sẽ gặp mạch đầy.",
				con >= 50 ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
		});
		k.ngayMoi((s, n) -> {
			long nay = s.overworld().getGameTime();
			if (so(k).entrySet().removeIf(e -> hoi(e.getValue().getAsJsonArray().get(0).getAsDouble(), nay - e.getValue().getAsJsonArray().get(1).getAsLong(), ngay) >= 100)) k.ghi();
		});
		k.trang("minecraft:diamond_pickaxe", (p, man) -> {
			man.them(Khoi.dong("Đào kim cương, ngọc lục bảo, vàng hay lưu ly có lúc được thêm một phần. Vùng càng cạn thì càng hiếm gặp."))
				.them(Khoi.dong("Để yên, mạch đầy lại sau chừng " + Math.round(ngay) + " ngày trong game. Cuốc phù phép lấy nguyên khối quặng thì không tính."));
			BlockPos o = p.blockPosition();
			o(man, k, p, "Vùng bạn đang đứng", o, canh, ngay);
			o(man, k, p, "Phía bắc", o.offset(0, 0, -canh), canh, ngay);
			o(man, k, p, "Phía nam", o.offset(0, 0, canh), canh, ngay);
			o(man, k, p, "Phía đông", o.offset(canh, 0, 0), canh, ngay);
			o(man, k, p, "Phía tây", o.offset(-canh, 0, 0), canh, ngay);
		}, (p, nut) -> {});
	}

	private static void o(dqchung.Man man, KhungCoChe k, ServerPlayer p, String ten, BlockPos o, int canh, double ngay) {
		double muc = muc(k, o(p.level().dimension().identifier().toString(), o.getX(), o.getZ(), canh), p.level().getServer().overworld().getGameTime(), ngay);
		man.them(Khoi.thanh(ten + ": " + Math.round(muc) + " %", muc / 100));
	}

	private static JsonObject so(KhungCoChe k) {
		if (!k.soTheGioi().has("vung")) k.soTheGioi().add("vung", new JsonObject());
		return k.soTheGioi().getAsJsonObject("vung");
	}

	private static double muc(KhungCoChe k, String vung, long nay, double ngay) {
		JsonArray a = so(k).getAsJsonArray(vung);
		return a == null ? 100 : hoi(a.get(0).getAsDouble(), nay - a.get(1).getAsLong(), ngay);
	}

	/** Món thưởng thêm của khối quặng quý, null khi không phải quặng tính. */
	private static String them(BlockState s) {
		if (s.is(Blocks.DIAMOND_ORE) || s.is(Blocks.DEEPSLATE_DIAMOND_ORE)) return "minecraft:diamond";
		if (s.is(Blocks.EMERALD_ORE) || s.is(Blocks.DEEPSLATE_EMERALD_ORE)) return "minecraft:emerald";
		if (s.is(Blocks.NETHER_GOLD_ORE)) return "minecraft:gold_nugget";
		if (s.is(BlockTags.GOLD_ORES)) return "minecraft:raw_gold";
		return s.is(Blocks.LAPIS_ORE) || s.is(Blocks.DEEPSLATE_LAPIS_ORE) ? "minecraft:lapis_lazuli" : null;
	}

	/** Mã ô vùng cạnh canh khối. */
	static String o(String chieu, int x, int z, int canh) {
		return chieu + "|" + Math.floorDiv(x, canh) + "," + Math.floorDiv(z, canh);
	}

	/** Mức mạch (0..100) sau qua tick; đầy lại hẳn từ 0 trong ngayDay ngày game. */
	static double hoi(double muc, long qua, double ngayDay) {
		return Math.min(100, muc + Math.max(0, qua) * 100 / (ngayDay * 24000));
	}

	static double sauDao(double muc, double hao) {
		return Math.max(0, muc - hao);
	}

	/** Tỉ lệ nhân theo mức mạch; trần xui chỉ còn khi mạch từ nửa trở lên để vùng cạn không tự bù. */
	static boolean duoc(double muc, double rut, double tiLe, long daTruot, int chac) {
		return muc > 0 && (rut < tiLe * muc / 100 || muc >= 50 && daTruot + 1 >= chac);
	}
}
