package dqcuudao;

import dqchung.CongTac;
import dqchung.DemMs;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Nhận thống kê từ mixin awardStat. Phễu này rất nóng: mọi việc khác đứng sau các phép thoát sớm. */
public final class NgheStat {
	/** Mixin đọc trường này trước mọi việc khác; chỉ true khi hệ bật và có người đã khai mở đang chơi. */
	public static volatile boolean dangBat;
	private static final Stat<?> CA = Stats.CUSTOM.get(Stats.FISH_CAUGHT);
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");

	private enum Kieu { QUANG, DA, GO, BIDUA, CAY, MIA }

	/** khoa: khoá điểm trong cấu hình. */
	private record Loai(Kieu kieu, String khoa) {}

	/** Khối vừa phá: trạng thái chín, dụng cụ và dấu của ô TRƯỚC khi phá, vì thống kê không mang những thứ đó. */
	private record Pha(int nhip, Block khoi, boolean chin, ItemStack cuoc, boolean nguoiDat, boolean sach) {}

	private static final Map<Block, Loai> KHOI = new IdentityHashMap<>();
	/** Món ăn được tính điểm Hoả Thực, kèm khoá điểm. */
	private static final Map<Item, String> MON = new IdentityHashMap<>();
	private static final Set<Block> TRU_DAT = new HashSet<>();
	private static final Map<UUID, Pha> PHA = new HashMap<>();
	/** Khối trong bảng KHOI mà phá bằng cuốc thường thì rơi ra chính nó. */
	private static final Set<Block> TU_ROI = new HashSet<>();

	private NgheStat() {}

	static void dangKy() {
		// Right Click Harvest ghi thống kê TRƯỚC khi bắn AFTER, chỉ kịp bắn BEFORE kèm ô: chụp dấu ô ngay ở đó
		PlayerBlockBreakEvents.BEFORE.register((w, ai, o, khoi, be) -> {
			if (dangBat && ai instanceof ServerPlayer p && CongTac.bat("cuudao")) {
				DauViTri.Cho cho = DauViTri.Cho.cua(w, o);
				PHA.put(p.getUUID(), new Pha(p.level().getServer().getTickCount(), khoi.getBlock(), chin(khoi), p.getMainHandItem().copy(),
					DauViTri.daDat(cho), DauViTri.sach(cho)));
			}
			return true;
		});
		PlayerBlockBreakEvents.AFTER.register((w, ai, o, khoi, be) -> {
			// dấu phá ghi cho MỌI người, kể cả người chưa khai mở: người khác đặt lại vào ô đó không được điểm
			if (!CongTac.bat("cuudao") || !(ai instanceof ServerPlayer p)) return;
			DauViTri.Cho cho = DauViTri.Cho.cua(w, o);
			boolean nguoiDat = DauViTri.daDat(cho), sach = DauViTri.sach(cho); // chụp trước: phá xong thì dấu đặt được gỡ
			DauViTri.pha(cho);
			if (dangBat) PHA.put(p.getUUID(), new Pha(p.level().getServer().getTickCount(), khoi.getBlock(), chin(khoi), p.getMainHandItem().copy(), nguoiDat, sach));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			PHA.clear();
		});
	}

	private static boolean chin(BlockState st) {
		Block b = st.getBlock();
		if (b instanceof CropBlock c) return c.isMaxAge(st);
		if (b instanceof NetherWartBlock) return st.getValue(NetherWartBlock.AGE) >= 3;
		if (b instanceof CocoaBlock) return st.getValue(CocoaBlock.AGE) >= 2;
		return true;
	}

	/** Dựng bảng phân loại; gọi lúc SERVER_STARTED, sau nạp lại datapack và sau tailai. */
	static void dungBang(MinecraftServer s) {
		dungKhoi();
		dungMon(s);
		dungTuRoi(s);
		TRU_DAT.clear();
		for (String ma : CauHinh.loaiTruDat) khoiTheoMa(ma, TRU_DAT::add);
	}

	private static void dungTuRoi(MinecraftServer s) {
		TU_ROI.clear();
		ItemStack cuoc = new ItemStack(Items.NETHERITE_PICKAXE);
		for (Block b : KHOI.keySet()) {
			try {
				if (roiChinhNo(b, s.overworld(), BlockPos.ZERO, null, cuoc)) TU_ROI.add(b);
			} catch (RuntimeException e) {
				// khối của mod khác ném lỗi: xếp phía an toàn (ô người đặt không ra điểm), không làm sập server
				LOG.warn("[CuuDao] khong tinh duoc vat roi cua {}: {}", BuiltInRegistries.BLOCK.getKey(b), e.toString());
				TU_ROI.add(b);
			}
		}
	}

	private static boolean roiChinhNo(Block b, ServerLevel w, BlockPos o, @Nullable ServerPlayer p, ItemStack cu) {
		return Block.getDrops(b.defaultBlockState(), w, o, null, p, cu).stream().anyMatch(x -> x.is(b.asItem()));
	}

	/** Quặng phá bằng cuốc thường vẫn rơi ra chính nó: lớp khối cần dấu ghi đĩa. */
	static boolean quangTuRoi(Block b) {
		Loai l = KHOI.get(b);
		return l != null && l.kieu() == Kieu.QUANG && TU_ROI.contains(b);
	}

	/** Đũa xây của Building Wands. */
	private static boolean laDua(ItemStack mon) {
		Identifier id = BuiltInRegistries.ITEM.getKey(mon.getItem());
		return id.getNamespace().equals("wands") && id.getPath().endsWith("_wand");
	}

	private static void khoiTheoMa(String ma, java.util.function.Consumer<Block> ham) {
		Identifier id = Identifier.tryParse(ma);
		if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(ham);
	}

	private static TagKey<Block> the(String ma) {
		return TagKey.create(Registries.BLOCK, Identifier.parse(ma));
	}

	private static void dungKhoi() {
		KHOI.clear();
		TagKey<Block> quang = the("c:ores");
		for (Block b : BuiltInRegistries.BLOCK) {
			BlockState st = b.defaultBlockState();
			String ma = BuiltInRegistries.BLOCK.getKey(b).getPath();
			Loai l = null;
			if (b == Blocks.ANCIENT_DEBRIS) l = new Loai(Kieu.QUANG, "codai");
			else if (ma.equals("nether_gold_ore")) l = new Loai(Kieu.QUANG, "vangnether");
			else if (ma.equals("nether_quartz_ore")) l = new Loai(Kieu.QUANG, "thachanh");
			else if (st.is(BlockTags.GOLD_ORES)) l = new Loai(Kieu.QUANG, "vang");
			else if (st.is(BlockTags.IRON_ORES)) l = new Loai(Kieu.QUANG, "sat");
			else if (st.is(BlockTags.COPPER_ORES)) l = new Loai(Kieu.QUANG, "dong");
			else if (st.is(quang)) {
				String khoa = ma.endsWith("coal_ore") ? "than" : ma.endsWith("redstone_ore") ? "dado" : ma.endsWith("lapis_ore") ? "lapis"
					: ma.endsWith("diamond_ore") ? "kimcuong" : ma.endsWith("emerald_ore") ? "ngoc" : "khac";
				l = new Loai(Kieu.QUANG, khoa);
			} else if (st.is(BlockTags.BASE_STONE_OVERWORLD) || st.is(BlockTags.BASE_STONE_NETHER) || b == Blocks.COBBLESTONE || b == Blocks.COBBLED_DEEPSLATE
				|| b == Blocks.END_STONE) l = new Loai(Kieu.DA, "da");
			else if (st.is(BlockTags.LOGS)) l = new Loai(Kieu.GO, "go");
			else if (b == Blocks.PUMPKIN || b == Blocks.MELON) l = new Loai(Kieu.BIDUA, "bidua");
			else if (b == Blocks.SUGAR_CANE || b == Blocks.BAMBOO || b == Blocks.CACTUS) l = new Loai(Kieu.MIA, "mia");
			else if (b instanceof CropBlock || b instanceof NetherWartBlock || b instanceof CocoaBlock) l = new Loai(Kieu.CAY, "cay");
			if (l != null) KHOI.put(b, l);
		}
		for (String ma : CauHinh.quangThem) khoiTheoMa(ma, b -> KHOI.put(b, new Loai(Kieu.QUANG, "khac")));
	}

	private static void dungMon(MinecraftServer s) {
		MON.clear();
		for (Item i : BuiltInRegistries.ITEM) {
			if (i == Items.CAKE) MON.put(i, "banhkem");
			else if (new ItemStack(i).has(DataComponents.FOOD)) MON.put(i, "mon");
		}
		for (Item i : thaoNguoc(s)) MON.remove(i);
		for (String ma : CauHinh.loaiTruMon) {
			Identifier id = Identifier.tryParse(ma);
			if (id != null) BuiltInRegistries.ITEM.getOptional(id).ifPresent(MON::remove);
		}
	}

	/** Món ăn quay vòng được: theo các công thức chỉ nhận một loại nguyên liệu, từ món đó đi một hồi lại về chính nó. */
	private static Set<Item> thaoNguoc(MinecraftServer s) {
		Map<Item, Set<Item>> ra = new IdentityHashMap<>();
		var ngu = SlotDisplayContext.fromLevel(s.overworld());
		for (RecipeHolder<?> h : s.getRecipeManager().getRecipes()) {
			Recipe<?> r = h.value();
			try {
				if (r.isSpecial()) continue;
				Item vao = motLoai(r.placementInfo().ingredients());
				if (vao == null) continue;
				for (RecipeDisplay d : r.display()) {
					ItemStack mon = d.result().resolveForFirstStack(ngu);
					if (!mon.isEmpty()) ra.computeIfAbsent(vao, k -> new HashSet<>()).add(mon.getItem());
				}
			} catch (RuntimeException e) {
				LOG.warn("[CuuDao] bo qua cong thuc {}: {}", h.id(), e.toString());
			}
		}
		Set<Item> vong = new HashSet<>();
		for (Item goc : MON.keySet()) {
			Deque<Item> cho = new ArrayDeque<>(ra.getOrDefault(goc, Set.of()));
			Set<Item> da = new HashSet<>();
			while (!cho.isEmpty()) {
				Item i = cho.poll();
				if (i == goc) {
					vong.add(goc);
					break;
				}
				if (da.add(i)) cho.addAll(ra.getOrDefault(i, Set.of()));
			}
		}
		return vong;
	}

	/** Loại duy nhất mà mọi ô nguyên liệu nhận; null nếu công thức cần hơn một loại. */
	private static @Nullable Item motLoai(List<Ingredient> o) {
		Item mot = null;
		for (Ingredient n : o) {
			var ds = n.items().limit(2).toList();
			if (ds.size() != 1 || mot != null && ds.get(0).value() != mot) return null;
			mot = ds.get(0).value();
		}
		return mot;
	}

	public static void nhan(ServerPlayer p, Stat<?> s, int n) {
		if (!dangBat) return;
		StatType<?> t = s.getType();
		if (t == Stats.CUSTOM) {
			if (s != CA) return;
		} else if (t != Stats.BLOCK_MINED && t != Stats.ITEM_CRAFTED) return;
		if (n <= 0 || !TuVi.daMo(p)) return;
		try (var dem = DemMs.do_("cuudao")) {
			if (t == Stats.CUSTOM) ca(p, n);
			else if (t == Stats.BLOCK_MINED) dao(p, (Block) s.getValue());
			else an(p, (Item) s.getValue(), n);
		}
	}

	/** Khoá điểm Hoả Thực của một món; null nếu không tính (không ăn được, tháo ngược được, bị loại). Bảng dựng ở dungBang. */
	static @Nullable String khoaMon(Item i) {
		return MON.get(i);
	}

	/** Hoả Thực: n món vừa chế, nướng hoặc múc. */
	static void an(ServerPlayer p, Item mon, int n) {
		String khoa = MON.get(mon);
		if (khoa != null) TuVi.cong(p, Dao.HOATHUC, BuiltInRegistries.ITEM.getKey(mon).toString(), CauHinh.diem(Dao.HOATHUC, khoa) * n, false);
	}

	/**
	 * Đặt một khối ở một ô, bằng tay (khoa "dat") hoặc bằng đũa ("dua"). Dấu ô ghi cho mọi người chơi; điểm chỉ cho người đã khai mở
	 * và chỉ khi ô đó chưa có ai đặt hay phá. Cây trồng, hạt và thực vật không ghi dấu, không tính.
	 */
	static void dat(ServerPlayer p, BlockPos o, Block b, String khoa) {
		boolean mia = b == Blocks.SUGAR_CANE || b == Blocks.BAMBOO || b == Blocks.CACTUS;
		DauViTri.Cho cho = DauViTri.Cho.cua(p.level(), o);
		// đặt hay thay bằng khối khác: quặng cũ (nếu có) không còn ở ô này, không được giữ chỗ trong sổ
		if (!quangTuRoi(b)) DauViTri.boBen(cho);
		if (!mia && (b instanceof VegetationBlock || b instanceof CocoaBlock || b instanceof CropBlock || b instanceof NetherWartBlock)) return;
		boolean moi = DauViTri.dat(cho);
		Loai l = KHOI.get(b);
		if (quangTuRoi(b)) DauViTri.datBen(cho);
		// mía, tre, xương rồng chỉ ghi dấu: đốt người đặt không ra điểm, đốt tự mọc thì ra
		// tuyết bột xúc lại bằng xô không để lại dấu phá nào: không tính, khỏi dời ô mà cày
		if (moi && !mia && b != Blocks.POWDER_SNOW && !TRU_DAT.contains(b) && TuVi.daMo(p))
			TuVi.cong(p, Dao.KIENTAO, BuiltInRegistries.BLOCK.getKey(b).toString(), CauHinh.diem(Dao.KIENTAO, khoa), false);
	}

	private static void dao(ServerPlayer p, Block b) {
		// đũa xây phá và thay khối không qua sự kiện phá nên không biết ô: cầm đũa thì không có điểm đào
		if (laDua(p.getMainHandItem())) return;
		UUID id = p.getUUID();
		int nhip = p.level().getServer().getTickCount();
		Pha ghi = PHA.get(id);
		if (ghi != null && (ghi.nhip() != nhip || ghi.khoi() != b)) ghi = null;
		// không có bản ghi (mod phá không bắn sự kiện nào, như mod chặt cả cây) thì không biết ô nào, coi như không phải người đặt
		boolean nguoiDat = ghi != null && ghi.nguoiDat();
		Loai l = KHOI.get(b);
		if (l == null) return;
		String ma = BuiltInRegistries.BLOCK.getKey(b).toString();
		switch (l.kieu()) {
			case QUANG, DA -> {
				ItemStack cuoc = ghi != null ? ghi.cuoc() : p.getMainHandItem();
				if (!cuoc.is(ItemTags.PICKAXES) || cuoc.getEnchantments().keySet().stream().anyMatch(h -> h.is(Enchantments.SILK_TOUCH))) return;
				// phá ra lại chính khối đó ở ô người đặt thì không tính; phá ra nguyên liệu thì tính, dù ai đặt
				if (TU_ROI.contains(b)) {
					if (nguoiDat) return;
					if (l.kieu() == Kieu.QUANG && ghi != null && !ghi.sach()) return;
				}
				TuVi.cong(p, Dao.KHAISON, l.kieu() == Kieu.DA ? TuVi.LOAI_DA : l.khoa(), CauHinh.diem(Dao.KHAISON, l.khoa()), false);
			}
			case GO, BIDUA -> {
				// khối tự rơi ra chính nó: chỉ ô người đặt là không tính. Khối khác (dưa): dụng cụ này trả lại chính nó (Silk Touch) thì không tính
				ItemStack cu = ghi != null ? ghi.cuoc() : p.getMainHandItem();
				boolean traLai = TU_ROI.contains(b) ? nguoiDat : roiChinhNo(b, p.level(), p.blockPosition(), p, cu);
				if (!traLai) TuVi.cong(p, Dao.DIENVIEN, ma, CauHinh.diem(Dao.DIENVIEN, l.khoa()), false);
			}
			case CAY, MIA -> {
				if (l.kieu() == Kieu.MIA && nguoiDat) return;
				// ô mía, xương rồng người đặt đã chặn ở trên; cây trồng phải chín (bản ghi lấy trạng thái trước khi phá)
				if (ghi == null || ghi.chin()) TuVi.cong(p, Dao.DIENVIEN, ma, CauHinh.diem(Dao.DIENVIEN, l.khoa()), false);
			}
		}
	}

	/** Mỗi bến 64×64 khối là một loại độ tươi. */
	static String ben(ServerPlayer p) {
		var o = p.fishing != null ? p.fishing.blockPosition() : p.blockPosition();
		return "ben:" + p.level().dimension().identifier() + ":" + (o.getX() >> 6) + "," + (o.getZ() >> 6);
	}

	private static void ca(ServerPlayer p, int n) {
		String loai = ben(p);
		boolean tuoi = DoTuoi.conTuoi(p.getUUID(), Dao.NGUAN, loai, TuVi.nguong(p, Dao.NGUAN, loai));
		if (TuVi.cong(p, Dao.NGUAN, loai, CauHinh.diem(Dao.NGUAN, "ca") * n, false) > 0 && tuoi) ChanY.me(p, loai);
	}
}
