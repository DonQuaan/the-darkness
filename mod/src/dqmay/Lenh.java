package dqmay;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Nội dung các lệnh /dqmay, mỗi lệnh trả một JSON. */
final class Lenh {
	private Lenh() {}

	static JsonObject kq(String loi) {
		JsonObject o = new JsonObject();
		o.addProperty("ok", loi == null);
		if (loi != null) o.addProperty("loi", loi);
		return o;
	}

	private static JsonArray mang(int[] a) {
		JsonArray r = new JsonArray();
		for (int v : a) r.add(v);
		return r;
	}

	static JsonObject ds(MinecraftServer s) {
		JsonObject o = kq(null);
		JsonArray mau = new JsonArray(), may = new JsonArray();
		Mau.ds().forEach(mau::add);
		for (So.May m : So.may.values()) {
			JsonObject j = new JsonObject();
			j.addProperty("id", m.id);
			j.addProperty("ten", m.ten);
			j.addProperty("chieu", m.chieu);
			JsonArray hop = new JsonArray();
			for (int v : new int[] {m.x, m.y, m.z, m.x + m.dx - 1, m.y + m.dy - 1, m.z + m.dz - 1}) hop.add(v);
			j.add("hop", hop);
			Boolean b = Canh.dangBat(s, m);
			j.addProperty("congTac", m.congTac == null ? "khong-co" : b == null ? "chua-nap" : b ? "bat" : "tat");
			j.addProperty("ngatLag", m.ngatLag);
			j.addProperty("msptThem", m.msptThem);
			j.addProperty("trangThai", m.trangThai);
			j.addProperty("canGat", m.congTac != null);
			if (m.congTac == null) j.addProperty("coNguoi", Canh.coNguoi(s, m));
			if (Mau.chayXa(m.ten)) {
				j.addProperty("giuChunk", LongQuai.dangGiu(m.id));
				j.addProperty("quaiLong", LongQuai.soQuai(m.id));
			}
			if (m.tuMay != null) j.addProperty("tuMay", m.tuMay);
			if (m.cho != null) j.add("cho", mang(m.cho));
			if (m.hop2 != null) j.add("hop2", mang(m.hop2));
			if (m.cotId != null) j.add("cot", mang(m.cot));
			if (m.bien != null) {
				JsonArray bien = new JsonArray();
				for (String d : m.bien) bien.add(d);
				j.add("bien", bien);
			}
			if (m.ngatLag && !Boolean.TRUE.equals(b) && Canh.nghiToiSang(m)) j.addProperty("lyDo", "Server nặng nhiều lần nên máy nghỉ tới 6 giờ sáng");
			may.add(j);
		}
		o.add("mau", mau);
		o.add("may", may);
		o.add("thongTin", Mau.thongTin());
		o.addProperty("mspt", Math.round(Canh.mspt(s) * 10) / 10.0);
		if (Viec.loiCuoi != null) o.addProperty("loiCuoi", Viec.loiCuoi);
		if (Doi.dang != null) o.addProperty("dangDoi", true);
		if (Doi.ketQua != null) o.add("doi", Doi.ketQua);
		return o;
	}

	/** Chỗ lượt đặt bị huỷ vì nạp xong mới thấy thú, dân làng: khoá = chiều, góc, mẫu; giá trị = số con. */
	private static final java.util.Map<String, Integer> daThay = new java.util.HashMap<>();
	private static final TagKey<Block> QUANG = TagKey.create(Registries.BLOCK, Identifier.parse("c:ores"));

	static void nhoThu(String chieu, BlockPos g, String ten, int so) {
		daThay.put(chieu + " " + g.toShortString() + " " + ten, so);
	}

	/** Đất đá tự nhiên chưa có trong các tag bên dưới. */
	private static final java.util.Set<String> DAT_DA = java.util.Set.of("gravel", "clay", "end_stone", "bedrock", "obsidian", "sulfur", "sulfur_spike", "potent_sulfur", "cinnabar",
		"calcite", "smooth_basalt", "amethyst_block", "dripstone_block", "pointed_dripstone", "magma_block", "sandstone", "red_sandstone", "bee_nest",
		"moss_carpet", "wild_garlic", // mọc sẵn trong rừng gỗ đỏ và đồng cỏ
		"raw_iron_block", "raw_copper_block"); // hai khối này nằm sẵn trong mạch quặng lớn

	/** Đất đá, cây cỏ tự nhiên. Game không nhớ ai đặt khối nào nên mọi thứ khác coi là của người chơi. */
	private static boolean tuNhien(BlockState s) {
		if (s.isAir() || s.canBeReplaced()) return true;
		String ten = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
		if (ten.startsWith("stripped_")) return false; // nằm trong tag gỗ nhưng là đồ người làm
		for (var t : java.util.List.of(BlockTags.BASE_STONE_OVERWORLD, BlockTags.BASE_STONE_NETHER, BlockTags.DIRT, BlockTags.SAND, BlockTags.TERRACOTTA, BlockTags.ICE, BlockTags.SNOW,
			BlockTags.LOGS, BlockTags.LEAVES, BlockTags.FLOWERS, BlockTags.NYLIUM, BlockTags.MOSS_BLOCKS, BlockTags.CORAL_BLOCKS, BlockTags.SUBSTRATE_OVERWORLD, BlockTags.ORES))
			if (s.is(t)) return true;
		return s.is(QUANG) || ten.endsWith("_ore") || DAT_DA.contains(ten); // quặng của mod thường không gắn tag
	}

	private record Kiem(JsonObject o, String chan, String canEp) {}

	/** Kết quả khi mẫu không chạy được ở chỗ này; không đếm khối để trang quản trị hiện thẳng câu báo. */
	private static Kiem saiCho(ServerLevel w, Mau mau, BlockPos g) {
		String sai = Slime.saiCho(w, mau, g);
		if (sai == null) return null;
		JsonObject o = new JsonObject();
		o.addProperty("saiCho", true);
		JsonArray y = Slime.goiY(w, mau, g);
		if (y != null) o.add("goiY", y);
		return new Kiem(o, sai + (y == null ? "" : " Thử đặt ở " + y.get(0) + " " + y.get(1) + " " + y.get(2) + "."), null);
	}

	/** Chỉ đọc. chan = không đặt được; canEp = đặt được nếu thêm "ep". */
	private static Kiem kiem(ServerLevel w, Mau mau, BlockPos g) {
		Kiem sai = saiCho(w, mau, g);
		if (sai != null) return sai;
		Khoi k = mau.khoi();
		String chieu = w.dimension().identifier().toString();
		JsonObject o = new JsonObject();
		boolean cao = g.getY() < w.getMinY() || g.getY() + k.dy - 1 > w.getMaxY();
		o.addProperty("vuotDoCao", cao);
		if (cao) return new Kiem(o, "vuot do cao cua the gioi", null);
		int la = 0, soBe = 0, ruong = 0;
		for (int i = 0; i < k.o.length; i++) {
			if (k.o[i] == null) continue; // máy không đụng ô này
			BlockPos p = k.vi(g, i);
			BlockState s = w.getBlockState(p); // nạp chunk nếu cần
			if (!tuNhien(s)) la++;
			if (!s.hasBlockEntity()) continue;
			BlockEntity b = w.getBlockEntity(p);
			if (b == null) continue;
			soBe++;
			// rương loot chưa mở thì không tính, và không được đụng isEmpty() kẻo sinh đồ
			if (b instanceof Container c && !(b instanceof RandomizableContainer r && r.getLootTable() != null) && !c.isEmpty()) ruong++;
		}
		boolean canCu = CauHinh.canCu.stream().anyMatch(v -> v.chieu().equals(chieu) && g.getX() <= v.x2() && g.getX() + k.dx > v.x1() && g.getZ() <= v.z2() && g.getZ() + k.dz > v.z1());
		var deMay = So.may.values().stream().filter(m -> m.de(chieu, g, k)).map(m -> m.id).findFirst().orElse(null);
		var hop = k.hop(g);
		int nguoi = (int) w.players().stream().filter(p -> hop.intersects(((ServerPlayer) p).getBoundingBox())).count();
		int thu = (int) Khoi.trongHop(w, hop).stream().filter(Viec::cuaNguoi).count();
		boolean chuaNap = false;
		for (int x = g.getX() >> 4; x <= (g.getX() + k.dx - 1) >> 4; x++)
			for (int z = g.getZ() >> 4; z <= (g.getZ() + k.dz - 1) >> 4; z++) chuaNap |= !w.areEntitiesLoaded(ChunkPos.pack(x, z));
		String khoa = chieu + " " + g.toShortString() + " " + mau.ten();
		if (chuaNap) thu = Math.max(thu, daThay.getOrDefault(khoa, 0));
		else daThay.remove(khoa);
		o.addProperty("thucThe", thu);
		o.addProperty("khoiNguoiChoi", la);
		o.addProperty("blockEntity", soBe);
		o.addProperty("ruongCoDo", ruong);
		o.addProperty("deCanCu", canCu);
		o.addProperty("deMay", deMay);
		o.addProperty("nguoiChoi", nguoi);
		String chan = deMay != null ? "de len may " + deMay : nguoi > 0 ? "co nguoi choi trong hop" : null;
		String canEp = la > 0 || ruong > 0 || canCu || thu > 0 ? "co khoi nguoi choi, ruong co do hoac can cu (them ep neu chac chan)" : null;
		return new Kiem(o, chan, canEp);
	}

	static JsonObject thu(ServerLevel w, String ten, BlockPos g) {
		try {
			Kiem k = kiem(w, Mau.doc(w.getServer(), ten), g);
			String loi = k.chan != null ? k.chan : k.canEp;
			JsonObject o = k.o;
			o.addProperty("ok", loi == null);
			if (loi != null) o.addProperty("loi", loi);
			return o;
		} catch (Exception e) {
			DqMay.LOG.warn("[May] thu {} loi", ten, e);
			return kq(e.getMessage());
		}
	}

	static JsonObject dat(ServerLevel w, String ten, BlockPos g, boolean ep) {
		try {
			return dat(w, Mau.doc(w.getServer(), ten), g, ep);
		} catch (Exception e) {
			DqMay.LOG.warn("[May] dat {} loi", ten, e);
			return kq(e.getMessage());
		}
	}

	static JsonObject dat(ServerLevel w, Mau mau, BlockPos g, boolean ep) {
		String ten = mau.ten();
		if (Viec.ban()) return kq("dang ban voi mot may khac");
		if (So.hong) return kq("so may hong, xem log");
		try {
			Kiem k = kiem(w, mau, g);
			String loi = k.chan != null ? k.chan : ep ? null : k.canEp;
			if (loi != null) {
				k.o.addProperty("ok", false);
				k.o.addProperty("loi", loi);
				return k.o;
			}
			So.May m = new So.May();
			m.id = So.idMoi();
			m.ten = ten;
			m.chieu = w.dimension().identifier().toString();
			m.x = g.getX();
			m.y = g.getY();
			m.z = g.getZ();
			m.dx = mau.khoi().dx;
			m.dy = mau.khoi().dy;
			m.dz = mau.khoi().dz;
			BlockPos c = mau.congTac(g);
			m.congTac = c == null ? null : new int[] {c.getX(), c.getY(), c.getZ()};
			m.msptThem = mau.msptThem();
			m.cho = mau.cho(g);
			m.hop2 = mau.hop2(g);
			m.cot = mau.cot(g);
			m.bien = mau.bien();
			m.trangThai = "dang-chup";
			So.may.put(m.id, m);
			Viec.batDau(w, m, mau.khoi(), mau.lenhSauDan(), ep);
			JsonObject o = kq(null);
			o.addProperty("id", m.id);
			o.addProperty("trangThai", "dang-dat");
			return o;
		} catch (Exception e) {
			DqMay.LOG.warn("[May] dat {} loi", ten, e);
			return kq(e.getMessage());
		}
	}

	static JsonObject go(MinecraftServer s, String id) {
		So.May m = So.may.get(id);
		return m != null && Doi.dang == null && Doi.doDang(m) ? kq("may dang doi do, go lai lenh doi de lam tiep") : goThang(s, id);
	}

	static JsonObject goThang(MinecraftServer s, String id) {
		So.May m = So.may.get(id);
		if (m == null) return kq("khong co may " + id);
		if (Viec.ban() || Doi.dang != null) return kq("dang ban voi mot may khac");
		// người treo máy trong hộp sẽ rơi khi máy biến mất: từ chối giống lúc đặt
		ServerLevel w = Canh.chieu(s, m.chieu);
		AABB hop = new AABB(m.x, m.y, m.z, m.x + m.dx, m.y + m.dy, m.z + m.dz);
		if (w.players().stream().anyMatch(p -> !p.isSpectator() && hop.intersects(p.getBoundingBox()))) return kq("co nguoi choi trong hop");
		try {
			Khoi cu = Khoi.doc(s, So.banChup(id));
			m.trangThai = "dang-go";
			So.luu();
			Viec.batDau(w, m, cu, null, true);
			JsonObject o = kq(null);
			o.addProperty("trangThai", "dang-go");
			return o;
		} catch (Exception e) {
			DqMay.LOG.error("[May] go {} loi", id, e);
			return kq("khong doc duoc ban chup: " + e.getMessage());
		}
	}

	static JsonObject gat(MinecraftServer s, String id, boolean bat) {
		So.May m = So.may.get(id);
		if (m == null) return kq("khong co may " + id);
		if (Doi.dang != null || Doi.doDang(m)) return kq("dang doi may, doi xong da");
		String loi = Canh.gat(s, m, bat);
		if (loi == null) {
			m.ngatLag = false; // người quản trị đã quyết, bộ canh không tự đổi lại
			So.luu();
		}
		return kq(loi);
	}
}
