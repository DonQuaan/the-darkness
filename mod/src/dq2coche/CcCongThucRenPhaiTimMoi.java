package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.Vung;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;

/**
 * Công thức rèn phải tìm mới biết: mở rương kho báu của thế giới có thể lục ra công thức của vùng ấy. Người tìm ra truyền được cho cả hội.
 * Rèn ở cạnh bàn rèn. Sổ thế giới: "day" {mã công thức: người truyền}. Hồ sơ: mã công thức = 1 khi tự tìm ra, "ruong" là rương đã lục.
 */
public final class CcCongThucRenPhaiTimMoi implements CoChe {
	private KhungCoChe k;

	@Override
	public void mo(KhungCoChe khung) {
		k = khung;
		k.dungKhoi((p, tay, hit) -> {
			boolean boQua = p.isSecondaryUseActive() && !(p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty()); // ngồi tay không thì rương vẫn mở
			if (tay == InteractionHand.MAIN_HAND && !boQua && !Guc.dangGuc(p)) lucRuong(p, hit.getBlockPos());
			return InteractionResult.PASS;
		});
		k.trang("minecraft:smithing_table", this::ve, (p, nut) -> {
			String[] x = nut.split(":", 2);
			LuatCongThuc.CongThuc c = x.length == 2 ? LuatCongThuc.tim(x[1]) : null;
			if (c != null && x[0].equals("ren") && biet(p, c.ma()) && !Guc.dangGuc(p)) ren(p, c);
			else if (c != null && x[0].equals("day") && HoSo.docSo(p, k.khoa(c.ma())) == 1 && !daDay().has(c.ma())) {
				daDay().addProperty(c.ma(), p.getScoreboardName());
				k.ghi();
				for (ServerPlayer q : p.level().getServer().getPlayerList().getPlayers()) Chu.chat(q, p.getScoreboardName() + " truyền cho cả hội công thức " + c.ten() + ".", ChatFormatting.GOLD);
			}
			k.moTrang(p);
		});
	}

	private void lucRuong(ServerPlayer p, BlockPos o) {
		ServerLevel w = p.level();
		boolean khoBau = w.getBlockEntity(o) instanceof RandomizableContainerBlockEntity r
			&& (r.getLootTable() != null || BuiltInRegistries.BLOCK.getKey(r.getBlockState().getBlock()).getNamespace().equals("lootr"));
		if (!khoBau) return;
		LuatCongThuc.CongThuc c = LuatCongThuc.theoVung(Vung.cua(w, o));
		if (c == null || biet(p, c.ma())) return;
		String ds = LuatCongThuc.ghiRuong(HoSo.docChu(p, k.khoa("ruong")), w.dimension().identifier() + "@" + o.asLong(), 64);
		if (ds == null) return;
		HoSo.ghiChu(p, k.khoa("ruong"), ds);
		long truot = HoSo.docSo(p, k.khoa("truot"));
		boolean trung = Mon2.trung(p.getRandom().nextDouble(), k.so("ti_le", 0.25), truot, k.nguyen("chac", 4));
		if (trung && k.tranGio(p, "tim", 1, k.nguyen("tran_tim", 2)) > 0) {
			HoSo.ghiSo(p, k.khoa("truot"), 0);
			HoSo.ghiSo(p, k.khoa(c.ma()), 1);
			Chu.chat(p, "Trong rương có công thức " + c.ten() + ". Mở Sổ Thắp Đêm để rèn hoặc truyền cho cả hội.", ChatFormatting.GOLD);
		} else {
			HoSo.ghiSo(p, k.khoa("truot"), truot + 1);
			// đã trúng mà hết lượt giờ này: giữ số lần trượt để rương sau giờ này chắc chắn có
			k.nhanh(p, trung ? "Bạn đã tìm đủ công thức cho giờ chơi này. Lát nữa lục rương khác sẽ có."
				: "Rương này không giấu công thức. Lục rương khác ở " + Vung.ten(Vung.cua(w, o)) + ".", ChatFormatting.GRAY);
		}
	}

	private void ve(ServerPlayer p, Man man) {
		man.them(Khoi.the("Rương kho báu chưa ai mở có thể giấu công thức của vùng đó. Rèn khi đứng cạnh bàn rèn.").mau("gold"));
		man.them(Khoi.dong("Mỗi giờ chơi tìm tối đa " + k.nguyen("tran_tim", 2) + " công thức và rèn tối đa " + k.nguyen("tran_ren", 3) + " món."));
		for (LuatCongThuc.CongThuc c : LuatCongThuc.DS) {
			if (!biet(p, c.ma())) {
				man.them(Khoi.muc("Chưa biết " + c.ten() + ". Lục rương ở " + String.join(", ", c.vung().stream().map(Vung::ten).toList())).mon("minecraft:map"));
				continue;
			}
			List<String> can = new ArrayList<>();
			LuatCongThuc.doc(c.can()).forEach((id, n) -> can.add(n + " " + LuatCongThuc.TEN.get(id)));
			Khoi muc = Khoi.muc(c.ten() + ": " + String.join(", ", can)).mon("minecraft:" + c.mon()).nut("ren:" + c.ma(), "Rèn");
			if (HoSo.docSo(p, k.khoa(c.ma())) == 1 && !daDay().has(c.ma())) muc.nut("day:" + c.ma(), "Truyền cho cả hội");
			man.them(muc);
		}
	}

	private void ren(ServerPlayer p, LuatCongThuc.CongThuc c) {
		if (BlockPos.betweenClosedStream(p.blockPosition().offset(-4, -2, -4), p.blockPosition().offset(4, 2, 4)).noneMatch(o -> p.level().getBlockState(o).is(Blocks.SMITHING_TABLE))) {
			Chu.chat(p, "Đứng cạnh một bàn rèn rồi bấm Rèn.", ChatFormatting.YELLOW);
			return;
		}
		List<ItemStack> tron = p.getInventory().getNonEquipmentItems().stream().filter(s -> !s.isEmpty() && Mon2.dau(s) == null && !s.has(DataComponents.CUSTOM_DATA) && !s.has(DataComponents.CUSTOM_NAME)).toList();
		Map<String, Integer> can = LuatCongThuc.doc(c.can()), co = new HashMap<>();
		for (ItemStack s : tron) co.merge(LuatCongThuc.maGoc(BuiltInRegistries.ITEM.getKey(s.getItem())), s.getCount(), Integer::sum);
		String thieu = LuatCongThuc.thieu(co, can);
		if (thieu != null) Chu.chat(p, "Chưa đủ " + LuatCongThuc.TEN.get(thieu) + " trong túi.", ChatFormatting.YELLOW);
		else if (k.tranGio(p, "ren", 1, k.nguyen("tran_ren", 3)) == 0) Chu.chat(p, "Tay đã mỏi. Chơi thêm một lúc rồi rèn tiếp.", ChatFormatting.YELLOW);
		else {
			ItemStack ra = LuatCongThuc.tao(c, p.registryAccess()); // tạo xong mới trừ, lỗi thì không mất nguyên liệu
			LuatCongThuc.lay(tron, can);
			if (!p.getInventory().add(ra)) p.spawnAtLocation(p.level(), ra);
			Chu.chat(p, "Rèn xong " + c.ten() + ".", ChatFormatting.GOLD);
		}
	}

	private boolean biet(ServerPlayer p, String ma) { return daDay().has(ma) || HoSo.docSo(p, k.khoa(ma)) == 1; }

	private JsonObject daDay() {
		if (!k.soTheGioi().has("day")) k.soTheGioi().add("day", new JsonObject());
		return k.soTheGioi().getAsJsonObject("day");
	}
}

/** Bảng công thức (mỗi vùng thuộc đúng một công thức), phần đếm thuần và việc tạo món. */
final class LuatCongThuc {
	/** phep và can viết "mã:số" cách nhau bằng khoảng trắng, mã của game gốc. */
	record CongThuc(String ma, String ten, List<String> vung, String mon, String phep, String can) {}

	static final List<CongThuc> DS = List.of(
		new CongThuc("than_hong", "Kiếm Than Hồng", List.of("nether"), "diamond_sword", "sharpness:3 fire_aspect:2", "diamond:3 blaze_rod:6 magma_cream:8"),
		new CongThuc("duc_da", "Cuốc Đục Đá Sâu", List.of("long_dat", "co_may"), "diamond_pickaxe", "efficiency:4 unbreaking:3", "diamond:4 redstone:32 amethyst_shard:16"),
		new CongThuc("bang_son", "Giáp Ngực Băng Sơn", List.of("nui_bang", "bau_troi"), "diamond_chestplate", "protection:3 unbreaking:3", "diamond:9 packed_ice:16 leather:8"),
		new CongThuc("rung_tham", "Cung Rừng Thẳm", List.of("rung_dam", "nghia_dia"), "bow", "power:4 unbreaking:2", "string:24 slime_ball:8 gold_ingot:8"),
		new CongThuc("cat_bay", "Ủng Cát Bay", List.of("sa_mac", "phe_tich", "san_chuong"), "diamond_boots", "feather_falling:4 protection:2", "diamond:4 feather:16 gold_ingot:8"),
		new CongThuc("tho_lan", "Mũ Thợ Lặn", List.of("bien_sau", "bai_trieu", "the_end"), "diamond_helmet", "respiration:3 aqua_affinity:1", "diamond:5 prismarine_shard:16 ink_sac:8"));

	static final Map<String, String> TEN = Map.ofEntries(Map.entry("diamond", "kim cương"), Map.entry("blaze_rod", "que quỷ lửa"),
		Map.entry("magma_cream", "kem dung nham"), Map.entry("redstone", "bụi đá đỏ"), Map.entry("amethyst_shard", "mảnh thạch anh tím"),
		Map.entry("packed_ice", "băng nén"), Map.entry("leather", "miếng da"), Map.entry("string", "sợi tơ"), Map.entry("slime_ball", "cục nhớt"),
		Map.entry("gold_ingot", "thỏi vàng"), Map.entry("feather", "lông vũ"), Map.entry("prismarine_shard", "mảnh lăng trụ biển"), Map.entry("ink_sac", "túi mực"));

	static CongThuc tim(String ma) {
		return DS.stream().filter(c -> c.ma().equals(ma)).findFirst().orElse(null);
	}

	static CongThuc theoVung(String vung) {
		return DS.stream().filter(c -> c.vung().contains(vung)).findFirst().orElse(null);
	}

	/** Mã ngắn của món game gốc; món của mod khác trùng tên thì không tính. */
	static String maGoc(Identifier id) { return id.getNamespace().equals("minecraft") ? id.getPath() : ""; }

	static Map<String, Integer> doc(String chu) {
		Map<String, Integer> ra = new LinkedHashMap<>();
		for (String x : chu.split(" ")) ra.put(x.substring(0, x.indexOf(':')), Integer.parseInt(x.substring(x.indexOf(':') + 1)));
		return ra;
	}

	/** Mã nguyên liệu đầu tiên còn thiếu, null khi đủ. */
	static String thieu(Map<String, Integer> co, Map<String, Integer> can) {
		return can.entrySet().stream().filter(e -> co.getOrDefault(e.getKey(), 0) < e.getValue()).map(Map.Entry::getKey).findFirst().orElse(null);
	}

	/** Ghi thêm một rương vào danh sách ngăn bằng dấu "|", giữ toiDa rương gần nhất; null khi rương ấy đã lục rồi. */
	static String ghiRuong(String ds, String ruong, int toiDa) {
		List<String> x = new ArrayList<>(ds.isEmpty() ? List.of() : List.of(ds.split("\\|")));
		if (x.contains(ruong)) return null;
		x.add(ruong);
		return String.join("|", x.subList(Math.max(0, x.size() - toiDa), x.size()));
	}

	/** Trừ đúng số nguyên liệu khỏi các chồng đồ thường; gọi sau khi thieu() báo đủ. */
	static void lay(List<ItemStack> tron, Map<String, Integer> can) {
		Map<String, Integer> con = new LinkedHashMap<>(can);
		for (ItemStack s : tron) {
			String id = maGoc(BuiltInRegistries.ITEM.getKey(s.getItem()));
			int lay = Math.min(s.getCount(), con.getOrDefault(id, 0));
			if (lay > 0) {
				s.shrink(lay);
				con.merge(id, -lay, Integer::sum);
			}
		}
	}

	static ItemStack tao(CongThuc c, HolderLookup.Provider so) {
		ItemStack ra = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(c.mon())));
		ra.set(DataComponents.CUSTOM_NAME, Component.literal(c.ten()).withStyle(x -> x.withItalic(false).withColor(ChatFormatting.GOLD)));
		var phep = so.lookupOrThrow(Registries.ENCHANTMENT);
		doc(c.phep()).forEach((id, cap) -> ra.enchant(phep.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Identifier.withDefaultNamespace(id))), cap));
		return ra;
	}
}
