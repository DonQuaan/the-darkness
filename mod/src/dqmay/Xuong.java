package dqmay;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dqchung.CongTac;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Phần ruột của các máy khai khoá "xuong" (công tắc "may.xuong"). Mỗi giây: hạ quái trong buồng, nhặt đồ rơi, chia từng món vào đúng ngăn,
 * gặt rồi trồng lại ô chín, chế đồ. Không phễu, không đá đỏ nên máy đứng xa người vẫn nhẹ. Món không có ngăn, hay ngăn đã đầy, thì để nằm trong buồng cho game tự dọn.
 *   "buong": [[x1,y1,z1,x2,y2,z2]...]  ruột buồng quái        "ruong": [[x1,y1,z1,x2,y2,z2]...]  lớp cây trồng
 *   "ngan": [{"vat": [mã...], "o": [[x,y,z]...]}...]  rương của từng loại
 *   "che": [{"vao": {mã: số}, "ra": mã, "so": số, "khiDuoi": số}...]  lấy ở ngăn, trả vào ngăn; khiDuoi = chỉ chế khi món ra còn ít hơn chừng này
 */
final class Xuong {
	private static final int NHIP = 20, NHIP_GAT = 100, TUOI_HA = 40;

	private record Ngan(Set<Item> vat, List<BlockPos> o) {}

	private record Che(Map<Item, Integer> vao, Item ra, int so, int khiDuoi) {}

	record Xu(List<int[]> buong, List<int[]> ruong, List<Ngan> ngan, List<Che> che) {}

	private static final Map<String, Xu> XU = new HashMap<>();
	private static final Map<String, Khoi> KHOI = new HashMap<>();
	/** Máy có mọi ngăn đã đầy: lồng nghỉ. */
	private static final Set<String> day = new HashSet<>();

	private Xuong() {}

	static boolean day(String id) {
		return day.contains(id);
	}

	static void datLai() {
		XU.clear();
		KHOI.clear();
		day.clear();
	}

	static Xu doc(JsonObject o) {
		List<Ngan> ngan = new ArrayList<>();
		for (JsonElement e : mang(o, "ngan")) {
			Set<Item> vat = new HashSet<>();
			for (JsonElement v : mang(e.getAsJsonObject(), "vat")) vat.add(mon(v.getAsString()));
			ngan.add(new Ngan(vat, so(e.getAsJsonObject(), "o", 3).stream().map(a -> new BlockPos(a[0], a[1], a[2])).toList()));
		}
		List<Che> che = new ArrayList<>();
		for (JsonElement e : mang(o, "che")) {
			JsonObject c = e.getAsJsonObject();
			Map<Item, Integer> vao = new HashMap<>();
			c.getAsJsonObject("vao").entrySet().forEach(v -> vao.put(mon(v.getKey()), v.getValue().getAsInt()));
			che.add(new Che(vao, mon(c.get("ra").getAsString()), c.get("so").getAsInt(), c.has("khiDuoi") ? c.get("khiDuoi").getAsInt() : Integer.MAX_VALUE));
		}
		return new Xu(so(o, "buong", 6), so(o, "ruong", 6), ngan, che);
	}

	private static JsonArray mang(JsonObject o, String k) {
		return o.has(k) ? o.getAsJsonArray(k) : new JsonArray();
	}

	private static Item mon(String ten) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.parse(ten)).orElseThrow(() -> new IllegalArgumentException("khong co vat pham " + ten));
	}

	private static List<int[]> so(JsonObject o, String k, int n) {
		List<int[]> r = new ArrayList<>();
		for (JsonElement e : mang(o, k)) {
			int[] a = e.getAsJsonArray().asList().stream().mapToInt(JsonElement::getAsInt).toArray();
			if (a.length != n) throw new IllegalArgumentException("xuong." + k + " can " + n + " so");
			r.add(a);
		}
		return r;
	}

	static void tick(MinecraftServer s) {
		if (s.getTickCount() % NHIP != 0 || !CongTac.bat("may.xuong")) return;
		for (So.May m : So.may.values()) {
			JsonObject x = "xong".equals(m.trangThai) ? Mau.xuong(m.ten) : null;
			ServerLevel w = x == null ? null : Canh.chieu(s, m.chieu);
			if (w == null || !napDu(w, m)) continue;
			try {
				nhip(w, m, XU.computeIfAbsent(m.ten, t -> doc(x)), s.getTickCount() % NHIP_GAT == 0);
			} catch (IOException | RuntimeException e) {
				DqMay.LOG.error("[May] xuong {} loi", m.id, e);
			}
		}
	}

	private static boolean napDu(ServerLevel w, So.May m) {
		for (int x = m.x >> 4; x <= (m.x + m.dx - 1) >> 4; x++)
			for (int z = m.z >> 4; z <= (m.z + m.dz - 1) >> 4; z++) if (!w.getChunkSource().hasChunk(x, z)) return false;
		return true;
	}

	/** Một nhịp của một máy. Tắt cần thì chỉ dọn nốt buồng, không gặt không chế. */
	static void nhip(ServerLevel w, So.May m, Xu x, boolean gat) throws IOException {
		BlockPos g = m.goc();
		for (int[] b : x.buong) {
			AABB hop = new AABB(g.getX() + b[0], g.getY() + b[1], g.getZ() + b[2], g.getX() + b[3] + 1, g.getY() + b[4] + 1, g.getZ() + b[5] + 1);
			for (ItemEntity e : w.getEntitiesOfClass(ItemEntity.class, hop, Entity::isAlive)) {
				// chỉ nhặt món có ngăn; món lạ (kể cả đồ người chơi rơi vào) để nằm đó, game tự dọn sau 5 phút
				int con = cat(w, g, x, e.getItem());
				if (con == 0) e.discard();
				else if (con < e.getItem().getCount()) e.setItem(e.getItem().copyWithCount(con));
			}
			for (Mob q : w.getEntitiesOfClass(Mob.class, hop, q -> q.isAlive() && q.tickCount >= TUOI_HA && !Viec.cuaNguoi(q))) q.kill(w);
		}
		if (Boolean.TRUE.equals(Canh.dangBat(w.getServer(), m))) {
			if (gat && !x.ruong.isEmpty()) {
				Khoi k = KHOI.get(m.ten);
				if (k == null) KHOI.put(m.ten, k = Mau.doc(w.getServer(), m.ten).khoi());
				for (int[] r : x.ruong)
					for (int i = r[0]; i <= r[3]; i++) for (int j = r[1]; j <= r[4]; j++) for (int l = r[2]; l <= r[5]; l++) gat(w, g, x, k, i, j, l);
			}
			for (Che c : x.che) che(w, g, x, c);
		}
		if (x.ngan.stream().allMatch(n -> n.o.stream().allMatch(o -> !(w.getBlockEntity(g.offset(o)) instanceof Container c) || kin(c)))) day.add(m.id);
		else day.remove(m.id);
	}

	private static boolean kin(Container c) {
		for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).getCount() < Math.max(1, c.getItem(i).getMaxStackSize())) return false;
		return true;
	}

	/** Bỏ món vào ngăn của nó; trả số không còn chỗ. */
	static int cat(ServerLevel w, BlockPos g, Xu x, ItemStack mon) {
		ItemStack con = mon.copy();
		for (Ngan n : x.ngan) {
			if (con.isEmpty()) break;
			if (!n.vat.contains(con.getItem())) continue;
			for (BlockPos o : n.o) if (!con.isEmpty() && w.getBlockEntity(g.offset(o)) instanceof Container c) con = HopperBlockEntity.addItem(null, c, con, null);
		}
		return con.getCount();
	}

	private static boolean conCho(ServerLevel w, BlockPos g, Xu x, Item mon) {
		for (Ngan n : x.ngan) if (n.vat.contains(mon)) for (BlockPos o : n.o) if (w.getBlockEntity(g.offset(o)) instanceof Container c)
			for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).isEmpty()) return true;
		return false;
	}

	/** Một ô trồng: chín thì gặt và trồng lại, trống thì trồng bù, đất bị dẫm thì cày lại. Ngăn hết chỗ thì để cây đó. */
	private static void gat(ServerLevel w, BlockPos g, Xu x, Khoi k, int i, int j, int l) {
		BlockState mau = k.o[(j * k.dz + l) * k.dx + i];
		if (mau == null) return;
		BlockPos p = g.offset(i, j, l);
		BlockState s = w.getBlockState(p);
		if (s.is(Blocks.MELON) || s.is(Blocks.PUMPKIN)) {
			if (conCho(w, g, x, s.is(Blocks.MELON) ? net.minecraft.world.item.Items.MELON_SLICE : s.getBlock().asItem())) {
				Block.getDrops(s, w, p, null, null, ItemStack.EMPTY).forEach(d -> cat(w, g, x, d));
				w.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			}
			return;
		}
		if (mau.isAir()) return;
		Item giong = mau.getBlock().asItem();
		if (!s.is(mau.getBlock())) {
			if (!s.isAir() && !s.canBeReplaced() || !s.getFluidState().isEmpty()) return;
			if (j > 0 && k.o[((j - 1) * k.dz + l) * k.dx + i] instanceof BlockState nen && nen.is(Blocks.FARMLAND) && w.getBlockState(p.below()).is(Blocks.DIRT)) w.setBlock(p.below(), nen, Block.UPDATE_ALL);
			if (mau.canSurvive(w, p)) w.setBlock(p, mau, Block.UPDATE_ALL);
			return;
		}
		boolean chin = s.getBlock() instanceof CropBlock c && c.isMaxAge(s) || s.getBlock() instanceof NetherWartBlock && s.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE;
		if (chin) {
			List<ItemStack> ra = Block.getDrops(s, w, p, null, null, ItemStack.EMPTY);
			if (ra.stream().noneMatch(d -> conCho(w, g, x, d.getItem()))) return;
			for (ItemStack d : ra) if (d.is(giong)) { // một hạt để trồng lại
				d.shrink(1);
				break;
			}
			ra.stream().filter(d -> !d.isEmpty()).forEach(d -> cat(w, g, x, d));
			w.setBlock(p, mau, Block.UPDATE_CLIENTS);
		} else if (s.is(Blocks.SUGAR_CANE) || s.is(Blocks.CACTUS)) {
			int cao = 0;
			while (cao < 8 && w.getBlockState(p.above(cao + 1)).is(s.getBlock())) cao++;
			if (cao == 0 || !conCho(w, g, x, giong)) return;
			if (w.getBlockState(p.above(cao + 1)).is(Blocks.CACTUS_FLOWER)) w.setBlock(p.above(cao + 1), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			for (int h = cao; h > 0; h--) w.setBlock(p.above(h), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			cat(w, g, x, new ItemStack(giong, cao));
		}
	}

	private static int dem(ServerLevel w, BlockPos g, Xu x, Item mon) {
		int n = 0;
		for (Ngan a : x.ngan) if (a.vat.contains(mon)) for (BlockPos o : a.o) if (w.getBlockEntity(g.offset(o)) instanceof Container c) n += c.countItem(mon);
		return n;
	}

	private static void che(ServerLevel w, BlockPos g, Xu x, Che c) {
		if (!conCho(w, g, x, c.ra) || c.khiDuoi != Integer.MAX_VALUE && dem(w, g, x, c.ra) >= c.khiDuoi) return;
		for (var v : c.vao.entrySet()) if (dem(w, g, x, v.getKey()) < v.getValue()) return;
		for (var v : c.vao.entrySet()) {
			int con = v.getValue();
			for (Ngan a : x.ngan) if (a.vat.contains(v.getKey())) for (BlockPos o : a.o) if (con > 0 && w.getBlockEntity(g.offset(o)) instanceof Container r)
				for (int i = 0; i < r.getContainerSize() && con > 0; i++) if (r.getItem(i).is(v.getKey())) con -= r.removeItem(i, con).getCount();
		}
		cat(w, g, x, new ItemStack(c.ra, c.so));
	}
}
