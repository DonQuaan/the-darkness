package dqcuudao;

import com.google.gson.JsonElement;
import dqchung.CongTac;
import dqchung.HoSo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.LongSupplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Văn kiếp: nộp chín món, ba món cho mỗi Đạo trong ba Đạo cao điểm nhất.
 * Cấu hình đè bảng từng Đạo: "vanKiep": {"khaison": {"minecraft:calcite": [32, 64], ...}} (số lượng Trúc Cơ, Kim Đan).
 */
final class VanKiep {
	record Mon(Item mon, int so) {}

	private record Dong(String ma, int trucCo, int kimDan) {}

	private record Cho(int canh, long han) {}

	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");
	static final String KHOA_VAN = "cuudao.van";
	private static final long HAN_MS = 15_000;
	private static final Map<Dao, List<Dong>> MAC_DINH = new EnumMap<>(Dao.class);
	private static final Map<UUID, Cho> CHO = new HashMap<>();
	/** Đồng hồ của hạn xác nhận; bài thử tráo. */
	static LongSupplier gio = System::currentTimeMillis;

	private VanKiep() {}

	static {
		bang(Dao.KHAISON, "amethyst_block 8 24", "lapis_block 4 12", "redstone_block 6 16", "gold_block 2 6", "obsidian 8 24", "copper_block 8 16", "calcite 32 64");
		bang(Dao.SATPHAT, "bone_block 8 24", "gunpowder 16 48", "ender_pearl 8 16", "blaze_rod 8 24", "phantom_membrane 4 12", "breeze_rod 4 12", "slime_ball 12 32");
		bang(Dao.VIENDU, "packed_ice 16 48", "moss_block 16 48", "red_sand 32 64", "cherry_log 16 48", "mangrove_log 16 48", "blue_orchid 8 24", "terracotta 32 64");
		bang(Dao.KIENTAO, "bricks 32 64", "stone_bricks 48 64", "glass 32 64", "lantern 8 24", "bookshelf 6 16", "quartz_block 16 32", "scaffolding 32 64");
		bang(Dao.DIENVIEN, "hay_block 8 24", "pumpkin 16 48", "melon 16 48", "sugar_cane 32 64", "glow_berries 16 48", "beetroot 16 48", "cocoa_beans 16 48");
		bang(Dao.HOATHUC, "cake 1 2", "pumpkin_pie 8 24", "golden_carrot 8 24", "cookie 32 64", "baked_potato 32 64", "cooked_beef 16 48", "mushroom_stew 1 2");
		bang(Dao.NGUAN, "cod 16 48", "salmon 16 48", "pufferfish 3 8", "tropical_fish 3 8", "kelp 32 64", "sea_pickle 8 24", "ink_sac 12 32");
		bang(Dao.NGUTHU, "leather 16 48", "white_wool 24 64", "honeycomb 8 24", "feather 24 64", "rabbit_hide 8 24", "turtle_scute 2 5");
		bang(Dao.PHUKHI, "book 16 48", "amethyst_shard 16 48", "blaze_powder 16 48", "glowstone 8 24", "brewing_stand 1 2", "golden_apple 2 6", "anvil 1 2");
	}

	private static void bang(Dao d, String... dong) {
		List<Dong> ds = new ArrayList<>();
		for (String s : dong) {
			String[] t = s.split(" ");
			ds.add(new Dong("minecraft:" + t[0], Integer.parseInt(t[1]), Integer.parseInt(t[2])));
		}
		MAC_DINH.put(d, List.copyOf(ds));
	}

	static void dangKy() {}

	private static Map<Item, Integer> doi(List<Dong> ds, int canh) {
		Map<Item, Integer> m = new LinkedHashMap<>();
		for (Dong d : ds) {
			Identifier id = Identifier.tryParse(d.ma());
			int so = canh == 2 ? d.trucCo() : d.kimDan();
			if (id == null || so < 1 || so > 64) continue;
			BuiltInRegistries.ITEM.getOptional(id).ifPresent(i -> m.put(i, so));
		}
		return m;
	}

	/** Bảng của một Đạo theo cấu hình; thiếu, hỏng hoặc còn dưới ba món thì dùng mặc định. */
	private static Map<Item, Integer> bangCua(Dao d, int canh) {
		JsonElement cau = CauHinh.vanKiep.get(d.ma);
		if (cau != null) {
			try {
				List<Dong> ds = new ArrayList<>();
				for (var e : cau.getAsJsonObject().entrySet()) {
					var so = e.getValue().getAsJsonArray();
					ds.add(new Dong(e.getKey(), so.get(0).getAsInt(), so.get(1).getAsInt()));
				}
				Map<Item, Integer> m = doi(ds, canh);
				if (m.size() >= 3) return m;
				LOG.warn("[CuuDao] vanKiep.{} con duoi ba mon, dung mac dinh", d.ma);
			} catch (RuntimeException e) {
				LOG.error("[CuuDao] khoa vanKiep.{} hong, dung mac dinh: {}", d.ma, e.toString());
			}
		}
		return doi(MAC_DINH.get(d), canh);
	}

	/** Chọn tất định chín món khác nhau theo (uuid, cảnh giới, Đạo). */
	static List<Mon> chon(UUID id, int canh, List<Dao> boBa) {
		Map<Item, Integer> ra = new LinkedHashMap<>();
		for (Dao d : boBa) {
			long hat = id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 32) ^ (canh * 31L + d.ordinal()) * 0x9E3779B97F4A7C15L;
			hat = (hat ^ hat >>> 30) * 0xBF58476D1CE4E5B9L;
			Random r = new Random(hat ^ hat >>> 27);
			int con = 3;
			// bảng mặc định chỉ để bù khi cấu hình làm trùng hết với Đạo trước
			for (Map<Item, Integer> b : List.of(bangCua(d, canh), doi(MAC_DINH.get(d), canh))) {
				List<Item> ds = new ArrayList<>(b.keySet());
				Collections.shuffle(ds, r);
				for (Item i : ds) {
					if (con == 0) break;
					if (ra.putIfAbsent(i, b.get(i)) == null) con--;
				}
			}
		}
		List<Mon> ds = new ArrayList<>();
		ra.forEach((i, so) -> ds.add(new Mon(i, so)));
		return List.copyOf(ds);
	}

	/** Bộ ba đã chốt cho cảnh này; rỗng nếu chưa chốt. */
	private static List<Dao> daChot(ServerPlayer p, int canh) {
		String[] t = HoSo.docChu(p, KHOA_VAN).split(":");
		if (t.length != 2 || !t[0].equals(Integer.toString(canh))) return List.of();
		List<Dao> ds = new ArrayList<>();
		for (String ma : t[1].split(",")) {
			Dao d = Dao.cua(ma);
			if (d != null && !ds.contains(d)) ds.add(d);
		}
		return ds.size() == 3 ? ds : List.of();
	}

	/** Rỗng khi chưa mở được kiếp cho cảnh này. Lần mở đầu tiên chốt bộ ba Đạo. */
	static List<Mon> danhSach(ServerPlayer p, int canh) {
		if (!CongTac.bat("cuudao.kiep") || HoSo.docSo(p, TuVi.KHOA_MO) <= 0 || !CanhGioi.canKiep(canh) || canh != CanhGioi.cua(p) + 1) return List.of();
		List<Dao> boBa = daChot(p, canh);
		if (boBa.isEmpty()) {
			if (!CanhGioi.thieu(p, canh).isEmpty()) return List.of();
			boBa = java.util.Arrays.stream(Dao.values()).sorted(Comparator.comparingDouble((Dao d) -> TuVi.diem(p, d)).reversed()).limit(3).toList();
			HoSo.ghiChu(p, KHOA_VAN, canh + ":" + String.join(",", boBa.stream().map(d -> d.ma).toList()));
		}
		return chon(p.getUUID(), canh, boBa);
	}

	/** Lần đầu trả lời nhắc kèm danh sách; bấm lại trong 15 giây mới trừ. null = đã nộp. */
	static @Nullable String nop(ServerPlayer p) {
		if (!CongTac.bat("cuudao")) return DqCuuDao.CHUA_BAT;
		if (!CongTac.bat("cuudao.kiep")) return "Độ kiếp đang tắt.";
		if (HoSo.docSo(p, TuVi.KHOA_MO) <= 0) return CanhGioi.CHUA_KHAI_MO;
		int canh = CanhGioi.cua(p) + 1;
		if (canh > 3) return CanhGioi.TOI_DINH;
		if (!CanhGioi.canKiep(canh)) return "Lên " + CanhGioi.ten(canh) + " không cần độ kiếp.";
		if (HoSo.docSo(p, CanhGioi.KHOA_QUA) == canh) return "Bạn đã qua độ kiếp, chỉ còn đột phá.";
		TuVi.xa(p);
		List<String> thieu = CanhGioi.thieu(p, canh);
		if (!thieu.isEmpty()) return String.join(" ", thieu);
		Map<Item, Integer> can = new LinkedHashMap<>();
		List<String> du = new ArrayList<>(), con = new ArrayList<>();
		for (Mon m : danhSach(p, canh)) {
			can.put(m.mon(), m.so());
			String ten = new ItemStack(m.mon()).getHoverName().getString();
			du.add(m.so() + " " + ten);
			int co = 0;
			for (ItemStack s : p.getInventory().getNonEquipmentItems()) if (CanhGioi.khop(s, m.mon())) co += s.getCount();
			if (co < m.so()) con.add(ten + " " + co + "/" + m.so());
		}
		int[] tru = CanhGioi.tinhTru(p, can);
		if (tru == null) return "Còn thiếu: " + String.join(", ", con) + ".";
		long luc = gio.getAsLong();
		Cho cho = CHO.get(p.getUUID());
		if (cho == null || cho.canh() != canh || luc > cho.han()) {
			CHO.put(p.getUUID(), new Cho(canh, luc + HAN_MS));
			return "Sẽ mất: " + String.join(", ", du) + ". Bấm lần nữa trong 15 giây để nộp.";
		}
		CHO.remove(p.getUUID());
		CanhGioi.tru(p, tru);
		CanhGioi.quaKiep(p, canh);
		CanhGioi.DUONG.put(p.getUUID(), "van");
		return null;
	}
}
