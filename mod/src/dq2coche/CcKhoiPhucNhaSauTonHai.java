package dq2coche;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import dq2nen.*;
import dqchung.Guc;
import dqchung.Khoi;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Khôi phục nhà: khai một khung nhà, sau nổ hay bị phá thì dựng lại đúng khối ở chỗ đang trống bằng vật liệu trong kho của nhà. */
public final class CcKhoiPhucNhaSauTonHai implements CoChe {
	private record O(BlockPos b, BlockState s) {}

	@Override
	public void mo(KhungCoChe k) {
		int r = k.nguyen("ban_kinh", 5), cao = k.nguyen("cao", 7), toiDa = k.nguyen("toi_da_nha", 16), moiLan = k.nguyen("moi_lan", 64), tran = k.nguyen("tran_gio", 600), xa = k.nguyen("xa", 48);
		k.moiNguoi(200, p -> {
			if (!(KhoiNha.muc(k.soTheGioi(), "nha").get(p.getStringUUID()) instanceof JsonObject n) || !KhoiNha.gan(p, n, xa)) return;
			int thieu = thieu(p.level(), n).size();
			if (thieu > 0 && k.hoi(p, "bao", 6000)) k.nhanh(p, "Nhà bạn đang khuyết " + thieu + " khối. Mở Sổ Thắp Đêm để dựng lại.", ChatFormatting.YELLOW);
		});
		k.trang("minecraft:bricks", (p, man) -> {
			man.them(Khoi.dong("Đứng giữa nhà rồi khai: khung rộng " + (2 * r + 1) + " khối, cao " + cao + " khối, kể cả nền. Rương, lò dựng lại thì rỗng; cây trồng không tính."));
			if (!(KhoiNha.muc(k.soTheGioi(), "nha").get(p.getStringUUID()) instanceof JsonObject n)) { man.nut("chup", "Khai nhà tại đây"); return; }
			List<O> ds = KhoiNha.gan(p, n, xa) ? thieu(p.level(), n) : null;
			man.them(Khoi.the("Nhà tại " + KhoiNha.so(n, "x") + ", " + KhoiNha.so(n, "z") + (ds == null ? ": về gần mới nạp và dựng được." : ds.isEmpty() ? ": còn nguyên." : ": khuyết " + ds.size() + " khối.")));
			if (ds != null) can(ds).entrySet().stream().limit(10).forEach(e -> man.them(Khoi.muc("Cần " + e.getValue() + " " + KhoiNha.ten(e.getKey()) + ", kho có " + KhoiNha.so(KhoiNha.muc(n, "kho"), e.getKey())).mon(e.getKey())));
			if (ds != null) man.nut("nap", "Nạp vật liệu từ túi").nut("dung", "Dựng lại");
			man.nut("chup", "Khai lại (thay bản cũ)").nut("go", "Thôi giữ nhà");
		}, (p, nut) -> {
			if (Guc.dangGuc(p)) { Chu.chat(p, Guc.CHUA_DUNG, ChatFormatting.RED); return; }
			JsonObject tat = KhoiNha.muc(k.soTheGioi(), "nha"), n = tat.get(p.getStringUUID()) instanceof JsonObject x ? x : null;
			if (nut.equals("chup")) khai(k, p, tat, n, r, cao, toiDa, xa);
			else if (nut.equals("go") && n != null) {
				tat.remove(p.getStringUUID()); k.ghi();
				KhoiNha.muc(n, "kho").entrySet().forEach(e -> k.qua(p, e.getKey(), e.getValue().getAsInt()));
			} else if (nut.equals("nap") && n != null && KhoiNha.gan(p, n, xa)) {
				JsonObject kho = KhoiNha.muc(n, "kho"); int tong = 0;
				for (var e : can(thieu(p.level(), n)).entrySet()) {
					int duoc = KhoiNha.lay(p, e.getKey(), KhoiNha.canNap(e.getValue(), KhoiNha.so(kho, e.getKey())));
					if (duoc > 0) kho.addProperty(e.getKey(), KhoiNha.so(kho, e.getKey()) + duoc);
					tong += duoc;
				}
				k.ghi();
				Chu.chat(p, tong > 0 ? "Đã cất " + tong + " món vào kho của nhà." : "Túi bạn không có thứ nhà đang cần.", ChatFormatting.GOLD);
			} else if (nut.equals("dung") && n != null && KhoiNha.gan(p, n, xa) && k.hoi(p, "dung", 100)) dungLai(k, p, n, moiLan, tran);
			k.moTrang(p);
		});
	}
	private static void khai(KhungCoChe k, ServerPlayer p, JsonObject tat, JsonObject cu, int r, int cao, int toiDa, int xa) {
		// nhà đang khuyết mà khai đè thì những chỗ ấy bị quên luôn: bắt bấm hai lần
		int khuyet = cu != null && KhoiNha.gan(p, cu, xa) ? thieu(p.level(), cu).size() : 0;
		if (khuyet > 0 && k.hoi(p, "chac", 200)) { Chu.chat(p, "Nhà đang khuyết " + khuyet + " khối, khai lại là quên những chỗ đó. Bấm lần nữa nếu chắc.", ChatFormatting.YELLOW); return; }
		JsonArray ds = new JsonArray();
		KhoiNha.quet(p.level(), p.blockPosition(), r, -1, cao, (d, s) -> ds.add(KhoiNha.o(d, BlockState.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow())));
		if (ds.isEmpty() || cu == null && tat.size() >= toiDa) { Chu.chat(p, ds.isEmpty() ? "Quanh đây chưa có gì để giữ." : "Thế giới đã đủ số nhà được khai.", ChatFormatting.GRAY); return; }
		JsonObject n = KhoiNha.dau(p); n.add("ds", ds); n.add("kho", cu == null ? new JsonObject() : KhoiNha.muc(cu, "kho"));
		tat.add(p.getStringUUID(), n); k.ghi();
		Chu.chat(p, "Đã khai nhà, ghi nhớ " + ds.size() + " khối. Nạp vật liệu vào kho để sẵn sàng sửa.", ChatFormatting.GREEN);
	}
	private static void dungLai(KhungCoChe k, ServerPlayer p, JsonObject n, int moiLan, int tran) {
		ServerLevel w = p.level(); JsonObject kho = KhoiNha.muc(n, "kho"); int dat = 0, tra = 0;
		List<O> ds = thieu(w, n); // nửa trên của cửa và đầu giường (giá 0) đặt sau cùng, khi nửa kia đã có
		ds.sort(Comparator.<O>comparingInt(o -> KhoiNha.gia(o.s) == 0 ? 1 : 0).thenComparingInt(o -> o.b.getY()));
		Set<BlockPos> cho = ds.stream().map(O::b).collect(Collectors.toSet());
		// chỉ xem trần giờ còn mấy lượt, đặt được khối nào mới xin lượt ấy: trần không có đường trả lại
		int duocTra = Math.min(moiLan, k.conTran(p, "dung", tran));
		for (O o : ds) {
			String id = KhoiNha.vatLieu(o.s); int gia = KhoiNha.gia(o.s);
			// nửa sau của cửa, giường (giá 0) không tính vào trần: đã dựng nửa trước thì phải dựng đủ đôi
			if (gia > 0 && tra >= duocTra || id == null || KhoiNha.so(kho, id) < gia || !w.mayInteract(p, o.b) || KhoiTam.la(w, o.b) || !w.isUnobstructed(o.s, o.b, CollisionContext.empty()) || !doiTac(w, o.b, o.s, cho)) continue;
			// ô bị khoá (nắp rương Kho, trong đấu trường, vùng bảo vệ) thì setBlock trả false: không trừ vật liệu, không tính lượt
			if (!w.setBlock(o.b, KhoiNha.sach(o.s, w.getFluidState(o.b).isSourceOfType(Fluids.WATER)), 2 | 16)) continue; // CHO-PHEP: dựng lại lâu dài khối chủ nhà đã khai, trả bằng vật liệu của chính họ
			if (gia > 0) { k.tranGio(p, "dung", 1, tran); tra++; }
			kho.addProperty(id, KhoiNha.so(kho, id) - gia); dat++;
		}
		k.ghi();
		Chu.chat(p, dat > 0 ? "Đã dựng lại " + dat + " khối." : "Chưa dựng được khối nào: kho thiếu vật liệu, chỗ bị chắn hoặc giờ chơi này đã sửa đủ.", ChatFormatting.GOLD);
	}
	/** Khối hai nửa: nửa trước cần chỗ cho nửa kia, nửa sau chỉ dựng khi đúng nửa trước đã đứng đó. */
	private static boolean doiTac(ServerLevel w, BlockPos b, BlockState s, Set<BlockPos> cho) {
		BlockPos kia = s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) ? (s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? b.above() : b.below())
			: !s.hasProperty(BlockStateProperties.BED_PART) ? null : b.relative(s.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT ? s.getValue(BlockStateProperties.HORIZONTAL_FACING) : s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
		return kia == null || KhoiNha.khopNua(s, w.getBlockState(kia)) || KhoiNha.gia(s) > 0 && cho.contains(kia) && w.getBlockState(kia).canBeReplaced();
	}
	/** Chỗ đã khai mà nay trống (không khí, nước, cỏ); chỗ đã có khối khác đặt vào thì để yên. */
	private static List<O> thieu(ServerLevel w, JsonObject n) {
		List<O> ra = new ArrayList<>();
		for (JsonElement e : n.getAsJsonArray("ds")) {
			BlockPos b = KhoiNha.cho(n, e.getAsJsonArray()); BlockState s = BlockState.CODEC.parse(JsonOps.INSTANCE, e.getAsJsonArray().get(3)).result().orElse(null);
			if (s != null && w.isLoaded(b) && w.getBlockState(b).getBlock() != s.getBlock() && w.getBlockState(b).canBeReplaced()) ra.add(new O(b, s));
		}
		return ra;
	}
	private static Map<String, Integer> can(List<O> ds) { Map<String, Integer> ra = new LinkedHashMap<>(); for (O o : ds) if (KhoiNha.vatLieu(o.s) != null && KhoiNha.gia(o.s) > 0) ra.merge(KhoiNha.vatLieu(o.s), KhoiNha.gia(o.s), Integer::sum); return ra; }

	/** Đồ dùng chung của hai cơ chế xây dựng (khôi phục nhà, công trường góp khối): sổ, khối giữ được, giá vật liệu, lấy đồ khỏi túi. */
	static final class KhoiNha {
		private KhoiNha() {}
		static JsonObject muc(JsonObject o, String k) { if (!o.has(k)) o.add(k, new JsonObject()); return o.getAsJsonObject(k); }
		static int so(JsonObject o, String k) { return o.has(k) ? o.get(k).getAsInt() : 0; }
		static int canNap(int thieu, int trongKho) { return Math.max(0, thieu - trongKho); }
		static BlockPos cho(JsonObject n, JsonArray a) { return new BlockPos(so(n, "x") + a.get(0).getAsInt(), so(n, "y") + a.get(1).getAsInt(), so(n, "z") + a.get(2).getAsInt()); }
		static JsonArray o(BlockPos d, JsonElement gi) { JsonArray a = new JsonArray(); a.add(d.getX()); a.add(d.getY()); a.add(d.getZ()); a.add(gi); return a; }
		static JsonObject dau(ServerPlayer p) { JsonObject n = new JsonObject(); n.addProperty("d", p.level().dimension().identifier().toString()); n.addProperty("x", p.getBlockX()); n.addProperty("y", p.getBlockY()); n.addProperty("z", p.getBlockZ()); return n; }
		static boolean gan(ServerPlayer p, JsonObject n, int xa) { return p.level().dimension().identifier().toString().equals(n.get("d").getAsString()) && p.blockPosition().closerThan(new BlockPos(so(n, "x"), so(n, "y"), so(n, "z")), xa); }
		/** Gọi f với (độ lệch so với gốc, khối) cho mọi khối giữ lại được, từ dưới lên. */
		static void quet(ServerLevel w, BlockPos g, int r, int duoi, int cao, BiConsumer<BlockPos, BlockState> f) {
			for (int y = duoi; y < duoi + cao; y++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
				BlockPos b = g.offset(x, y, z);
				if (w.isLoaded(b) && !KhoiTam.la(w, b) && vatLieu(w.getBlockState(b)) != null) f.accept(new BlockPos(x, y, z), w.getBlockState(b));
			}
		}
		static Map<String, String> tinhChat(BlockState s) { Map<String, String> m = new HashMap<>(); for (Property<?> t : s.getProperties()) m.put(t.getName(), String.valueOf(s.getValue(t)).toLowerCase(Locale.ROOT)); return m; }
		/** Vật phẩm trả cho khối này; null là khối không giữ (cỏ, tuyết phủ, không có vật phẩm, hoặc dựng lại sẽ sinh thêm đồ). */
		static String vatLieu(BlockState s) {
			Item i = s.getBlock().asItem();
			// khối bám nhiều mặt rơi ra mỗi mặt một món, dựng lại bằng một món là sinh thêm đồ
			if (s.isAir() || s.canBeReplaced() || s.getBlock() instanceof MultifaceBlock || i == Items.AIR || boQua(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(), tinhChat(s))) return null;
			return doiVatLieu(BuiltInRegistries.ITEM.getKey(i).toString());
		}
		static boolean boQua(String id, Map<String, String> t) { return t.containsKey("age") || t.containsKey("honey_level") || t.containsKey("charges") || "true".equals(t.get("extended")) || id.endsWith("_cauldron") || id.endsWith("spawner") || id.endsWith(":vault"); }
		/** Đất cỏ, đất ruộng, đường mòn không nhặt được nguyên khối nên trả bằng đất. */
		static String doiVatLieu(String id) { return id.equals("minecraft:grass_block") || id.equals("minecraft:farmland") || id.equals("minecraft:dirt_path") ? "minecraft:dirt" : id; }
		static int gia(BlockState s) { return gia(tinhChat(s)); }
		static int gia(Map<String, String> t) {
			if ("upper".equals(t.get("half")) || "head".equals(t.get("part"))) return 0;
			int n = "double".equals(t.get("type")) ? 2 : 1;
			for (String k : List.of("pickles", "candles", "eggs", "flower_amount", "segment_amount")) if (t.containsKey(k)) n *= Integer.parseInt(t.get(k));
			return n;
		}
		/** b là đúng nửa còn lại của khối hai nửa a: cùng loại, cùng hướng, khác nửa. */
		static boolean khopNua(BlockState a, BlockState b) {
			if (b.getBlock() != a.getBlock() || a.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && a.getValue(BlockStateProperties.HORIZONTAL_FACING) != b.getValue(BlockStateProperties.HORIZONTAL_FACING)) return false;
			return (gia(a) == 0) != (gia(b) == 0);
		}
		private static final Set<String> RONG = Set.of("level", "occupied", "powered", "can_summon", "shrieking", "sculk_sensor_phase", "eye", "hydration", "hatch");
		/** Trạng thái đem dựng: bỏ phần ruột (mùn trong thùng ủ, sách, đĩa, lọ) và phần đang chạy dở (đang có người nằm, đang bị nhấn).
		 * Khối ngậm nước chỉ ngậm lại khi ô ấy còn nguồn nước, kẻo dựng nhà thành ra đẻ nước. */
		static BlockState sach(BlockState s, boolean coNguonNuoc) {
			if (s.hasProperty(BlockStateProperties.WATERLOGGED)) s = s.setValue(BlockStateProperties.WATERLOGGED, s.getValue(BlockStateProperties.WATERLOGGED) && coNguonNuoc);
			for (Property<?> t : s.getProperties()) if (RONG.contains(t.getName()) || t.getName().startsWith("has_") || t.getName().startsWith("slot_")) s = veGoc(s, t);
			return s;
		}
		private static <T extends Comparable<T>> BlockState veGoc(BlockState s, Property<T> t) { return s.setValue(t, s.getBlock().defaultBlockState().getValue(t)); }
		static ItemStack mon(String id) { return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))); }
		static String ten(String id) { return Mon2.ten(mon(id)); }
		/** Lấy tối đa can món loại id khỏi túi, chỉ đồ trơn (không tên, không phù phép, không chứa gì); trả số lấy được. */
		static int lay(ServerPlayer p, String id, int can) {
			Item i = BuiltInRegistries.ITEM.getValue(Identifier.parse(id)); int duoc = 0;
			for (int o = 0; o < 36 && duoc < can; o++) {
				ItemStack s = p.getInventory().getItem(o);
				if (!s.is(i) || !s.getComponentsPatch().isEmpty()) continue;
				int n = Math.min(can - duoc, s.getCount()); s.shrink(n); duoc += n;
			}
			return duoc;
		}
	}
}
