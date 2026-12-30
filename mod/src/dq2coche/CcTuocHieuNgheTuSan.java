package dq2coche;

import dq2nen.*;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Tước hiệu nghề: đủ mốc rèn, nấu, đào theo thống kê thật của game thì mở một thao tác riêng của nghề; không cộng chỉ số nào. */
public final class CcTuocHieuNgheTuSan implements CoChe {
	static final String[] TEN = {"Thợ Rèn", "Đầu Bếp", "Thợ Mỏ"}, VIEC = {"đồ kim loại và kim cương đã rèn", "phần ăn đã nấu", "khối đá và quặng đã đào"};
	private static final String[] NUT = {"Sửa nhanh món đang cầm (cạnh đe)", "Nướng cả mẻ đang cầm (cạnh lửa trại)", "Gõ đá nghe dung nham quanh mình"};
	private static final Set<String> MON_NAU = Set.of("cooked_beef", "cooked_porkchop", "cooked_chicken", "cooked_mutton", "cooked_rabbit", "cooked_cod", "cooked_salmon",
		"baked_potato", "bread", "cake", "pumpkin_pie", "cookie", "mushroom_stew", "rabbit_stew", "beetroot_soup", "golden_carrot");
	private static final String HET = "Giờ này đã dùng đủ lượt, chơi thêm một lát rồi quay lại."; // câu trả khi chạm trần giờ
	static boolean laDoRen(String id, boolean coBen) { return coBen && List.of("iron", "golden", "copper", "diamond", "netherite").contains(id.split("_")[0]); }
	static boolean laDaDao(String id) { return id.equals("stone") || id.equals("deepslate") || id.equals("ancient_debris") || id.endsWith("_ore"); }
	/** Món chín của một món sống, null khi không nướng được. */
	static String chin(String id) { return id.equals("potato") ? "baked_potato" : List.of("beef", "porkchop", "chicken", "mutton", "rabbit", "cod", "salmon").contains(id) ? "cooked_" + id : null; }
	static int suaLai(int mon, int ben) { return Math.max(0, mon - Math.max(1, ben / 4)); } // độ mòn còn lại: mỗi lần hồi một phần tư độ bền
	static long nhanTuoc(long co, long[] lam, long[] moc) { // bit i là tước i; đã nhận thì giữ, dù mốc trong tệp đổi
		for (int i = 0; i < moc.length; i++) if (lam[i] >= moc[i]) co |= 1L << i;
		return co;
	}
	@Override public void mo(KhungCoChe k) {
		long[] moc = {k.nguyen("moc_ren", 30), k.nguyen("moc_nau", 128), k.nguyen("moc_dao", 1500)};
		int[] tran = {k.nguyen("tran_sua", 4), k.nguyen("tran_nuong", 4), k.nguyen("tran_nghe", 12)};
		int me = k.nguyen("me_nuong", 8); String co = k.khoa("co");
		k.moiNguoi(200, p -> {
			long cu = HoSo.docSo(p, co), moi = cu == 7 ? cu : nhanTuoc(cu, sanLuong(p), moc);
			if (moi == cu) return; HoSo.ghiSo(p, co, moi);
			for (int i = 0; i < 3; i++) if ((moi & ~cu & 1L << i) != 0) Chu.chat(p, "Bạn được phong tước hiệu " + TEN[i] + ". Mở Sổ Thắp Đêm, trang " + k.ten() + " để dùng thao tác mới.", ChatFormatting.GOLD);
		});
		k.trang("minecraft:anvil", (p, man) -> {
			long[] lam = sanLuong(p);
			String tin = k.nho(p, "tin", () -> "");
			if (!tin.isEmpty()) man.them(Khoi.dong(tin).mau("yellow"));
			k.quen(p, "tin"); // câu báo của lần bấm trước chỉ hiện một lượt
			for (int i = 0; i < 3; i++) man.them((HoSo.docSo(p, co) & 1L << i) != 0 ? Khoi.the(TEN[i] + " (tối đa " + tran[i] + " lượt mỗi giờ chơi)").mau("gold").nut("dung:" + i, NUT[i])
				: Khoi.thanh(TEN[i] + ": " + lam[i] + "/" + moc[i] + " " + VIEC[i], (double) lam[i] / moc[i]));
		}, (p, nut) -> {
			for (int i = 0; i < 3; i++) if (nut.equals("dung:" + i) && (HoSo.docSo(p, co) & 1L << i) != 0 && !Guc.dangGuc(p)) {
				String tin = i == 0 ? sua(k, p, tran[0]) : i == 1 ? nuong(k, p, tran[1], me) : ngheDa(k, p, tran[2]);
				k.quen(p, "tin"); k.nho(p, "tin", () -> tin);
			}
			k.moTrang(p);
		});
	}
	private static long[] sanLuong(ServerPlayer p) {
		long[] ra = new long[3]; // rèn, nấu, đào
		for (var m : BuiltInRegistries.ITEM) {
			String id = BuiltInRegistries.ITEM.getKey(m).getPath(); int nhom = MON_NAU.contains(id) ? 1 : laDoRen(id, true) && m.getDefaultInstance().isDamageableItem() ? 0 : -1;
			if (nhom >= 0) ra[nhom] += p.getStats().getValue(Stats.ITEM_CRAFTED.get(m));
		}
		for (var b : BuiltInRegistries.BLOCK) if (laDaDao(BuiltInRegistries.BLOCK.getKey(b).getPath())) ra[2] += p.getStats().getValue(Stats.BLOCK_MINED.get(b));
		return ra;
	}
	private static String sua(KhungCoChe k, ServerPlayer p, int tran) {
		if (!CcDemLuaTrai.ganKhoi(p, s -> s.is(net.minecraft.tags.BlockTags.ANVIL))) return "Đứng sát một cái đe rồi bấm lại.";
		ItemStack tay = p.getMainHandItem(); if (!tay.isDamaged()) return "Cầm món đang mòn trên tay chính."; if (!tay.has(net.minecraft.core.component.DataComponents.REPAIRABLE)) return "Món này không sửa bằng nguyên liệu được.";
		var vat = p.getInventory().getNonEquipmentItems().stream().filter(s -> s != tay && s.getComponentsPatch().isEmpty() && tay.isValidRepairItem(s)).findFirst().orElse(null);
		if (vat == null || k.tranGio(p, "sua", 1, tran) == 0) return vat == null ? "Trong túi chưa có nguyên liệu sửa đúng loại." : HET;
		vat.shrink(1); tay.setDamageValue(suaLai(tay.getDamageValue(), tay.getMaxDamage()));
		return "Đã sửa lại một phần tư độ bền, không tốn kinh nghiệm.";
	}
	private static String nuong(KhungCoChe k, ServerPlayer p, int tran, int me) {
		if (!CcDemLuaTrai.benLua(p)) return "Đứng cạnh một lửa trại đang cháy rồi bấm lại.";
		ItemStack tay = p.getMainHandItem(); String ra = chin(BuiltInRegistries.ITEM.getKey(tay.getItem()).getPath());
		if (ra == null || !tay.getComponentsPatch().isEmpty()) return "Cầm thịt, cá hoặc khoai tây sống trên tay chính.";
		if (k.tranGio(p, "nuong", 1, tran) == 0) return HET;
		int n = Math.min(me, tay.getCount()); tay.shrink(n); k.qua(p, "minecraft:" + ra, n);
		return "Đã nướng chín " + n + " phần.";
	}
	static String huong(int dx, int dy, int dz) { // hướng từ người tới chỗ lệch: chênh cao là chính thì trên, dưới; còn lại bốn phương
		if (Math.abs(dy) > Math.max(Math.abs(dx), Math.abs(dz))) return dy > 0 ? "phía trên" : "phía dưới";
		return Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "hướng đông" : "hướng tây") : (dz > 0 ? "hướng nam" : "hướng bắc");
	}
	private static String ngheDa(KhungCoChe k, ServerPlayer p, int tran) {
		if (k.tranGio(p, "nghe", 1, tran) == 0) return HET;
		BlockPos o = p.blockPosition();
		for (BlockPos c : BlockPos.withinManhattan(o, 8)) if (p.level().getBlockState(c).is(Blocks.LAVA)) // gần nhất trước
			return "Có dung nham cách " + c.distManhattan(o) + " khối, " + huong(c.getX() - o.getX(), c.getY() - o.getY(), c.getZ() - o.getZ()) + ".";
		return "Gõ đá nghe ngóng: trong 8 khối quanh bạn không có dung nham.";
	}
}
