package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.Man;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Bể cá: ngồi xuống cầm xô cá nhiệt đới bấm vào kính giữ nước để thả; trang trí quanh bể cho đẹp; cho cá đẻ ra màu mới. Cá ghi trong sổ thế giới. */
public final class CcBeCaTrungVaNhanGiong implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		k.dungMon((p, tay, mon) -> {
			if (!p.isShiftKeyDown() || !mon.is(Items.TROPICAL_FISH_BUCKET) || !(p.pick(5, 1, false) instanceof BlockHitResult h) || !BeCaCanh.laKinhBe(p.level(), h.getBlockPos())) return InteractionResult.PASS;
			JsonObject s = BeCaCanh.cua(k, p);
			JsonArray ca = s.getAsJsonArray("ca");
			if (ca.size() >= k.nguyen("suc_chua", 8)) k.nhanh(p, "Bể đã đầy. Mở Sổ Thắp Đêm để vớt bớt cá.", ChatFormatting.YELLOW);
			else {
				String c = LuatBeCa.ma(new int[] {mon.getOrDefault(DataComponents.TROPICAL_FISH_BASE_COLOR, DyeColor.WHITE).getId(), mon.getOrDefault(DataComponents.TROPICAL_FISH_PATTERN_COLOR, DyeColor.WHITE).getId(), mon.getOrDefault(DataComponents.TROPICAL_FISH_PATTERN, TropicalFish.Pattern.KOB).ordinal()});
				ca.add(c);
				if (!BeCaCanh.da(s).contains(c)) s.getAsJsonArray("da").add(c);
				s.addProperty("chieu", p.level().dimension().identifier().toString());
				s.addProperty("x", h.getBlockPos().getX());
				s.addProperty("y", h.getBlockPos().getY());
				s.addProperty("z", h.getBlockPos().getZ());
				k.ghi();
				if (!p.hasInfiniteMaterials()) p.setItemInHand(tay, new ItemStack(Items.WATER_BUCKET));
				Chu.chat(p, "Đã thả cá vào bể, hiện có " + ca.size() + " con. Trang Bể cá trong Sổ Thắp Đêm để chăm.", ChatFormatting.AQUA);
			}
			p.containerMenu.sendAllDataToRemote(); // máy người chơi đã tự đổ xô trên hình, gửi lại túi cho khớp
			return InteractionResult.SUCCESS;
		});
		k.trang("minecraft:tropical_fish_bucket", (p, m) -> ve(k, p, m), (p, nut) -> {
			if (!p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) return;
			JsonObject s = BeCaCanh.cua(k, p);
			JsonArray ca = s.getAsJsonArray("ca");
			if (!BeCaCanh.gan(p, s)) k.nhanh(p, "Phải đứng cạnh bể mới chăm được cá.", ChatFormatting.YELLOW);
			else if (nut.equals("de")) de(k, p, s);
			else if (nut.startsWith("vot:") && Integer.parseInt(nut.substring(4)) < ca.size()) {
				int i = Integer.parseInt(nut.substring(4));
				if (BeCaCanh.lay(p, Items.WATER_BUCKET)) p.getInventory().add(BeCaCanh.xoCa(ca.remove(i).getAsString()));
				else k.nhanh(p, "Cần một xô nước để vớt cá.", ChatFormatting.YELLOW);
				k.ghi();
			}
			k.moTrang(p);
		});
	}

	private void ve(KhungCoChe k, ServerPlayer p, Man m) {
		JsonObject s = BeCaCanh.cua(k, p);
		JsonArray ca = s.getAsJsonArray("ca");
		m.them(Khoi.the("Ngồi xuống, cầm xô cá nhiệt đới bấm vào tấm kính giữ nước để thả cá, mỗi người một bể. Cỏ biển, tảo, san hô, dưa biển, lá súng quanh bể làm bể đẹp và cũng được Mái Ấm tính tiện nghi khi đo nhà.").mon("minecraft:tropical_fish_bucket").mau("aqua"));
		if (ca.isEmpty()) return;
		if (BeCaCanh.gan(p, s)) {
			int d = BeCaCanh.diem(p.level(), s, k.nguyen("ban_kinh", 3));
			m.them(Khoi.thanh(LuatBeCa.hang(d) + " (" + d + "/14 điểm đẹp" + (d >= 10 ? ", cá dễ ra màu lạ hơn)" : ")"), d / 14.0));
		} else m.them(Khoi.dong("Bể ở (" + s.get("x").getAsInt() + ", " + s.get("y").getAsInt() + ", " + s.get("z").getAsInt() + "). Lại gần để cho cá đẻ hoặc vớt."));
		for (int i = 0; i < ca.size(); i++) m.them(Khoi.muc("Cá " + LuatBeCa.moTa(ca.get(i).getAsString())).mon("minecraft:tropical_fish").nut("vot:" + i, "Vớt ra"));
		m.them(Khoi.dong("Đã gặp " + s.getAsJsonArray("da").size() + " kiểu màu. Mỗi giờ chơi cá đẻ tối đa " + k.nguyen("luot_gio", 4) + " lần, kiểu màu mới được Tro Canh.")).nut("de", "Cho cá đẻ (tốn 1 cỏ biển)");
	}

	private void de(KhungCoChe k, ServerPlayer p, JsonObject s) {
		JsonArray ca = s.getAsJsonArray("ca");
		if (ca.size() < 2 || ca.size() >= k.nguyen("suc_chua", 8)) k.nhanh(p, "Cần từ hai con và còn chỗ trong bể.", ChatFormatting.YELLOW);
		else if (!BeCaCanh.co(p, Items.SEAGRASS)) k.nhanh(p, "Cần một cỏ biển để cho cá ăn.", ChatFormatting.YELLOW);
		else if (k.tranGio(p, "de", 1, k.nguyen("luot_gio", 4)) == 0) k.nhanh(p, "Cá đã đẻ đủ cho giờ chơi này.", ChatFormatting.YELLOW);
		else {
			BeCaCanh.lay(p, Items.SEAGRASS);
			var r = p.getRandom();
			int a = r.nextInt(ca.size()), b = (a + 1 + r.nextInt(ca.size() - 1)) % ca.size(), truot = s.has("truot") ? s.get("truot").getAsInt() : 0;
			Set<String> da = BeCaCanh.da(s);
			String con = LuatBeCa.ma(LuatBeCa.lai(LuatBeCa.so(ca.get(a).getAsString()), LuatBeCa.so(ca.get(b).getAsString()), new double[] {r.nextDouble(), r.nextDouble(), r.nextDouble(), r.nextDouble()},
				BeCaCanh.diem(p.level(), s, k.nguyen("ban_kinh", 3)) >= 10 ? k.so("dot_bien_dep", 0.35) : k.so("dot_bien", 0.15), truot + 1 >= k.nguyen("chac", 4), da));
			ca.add(con);
			boolean moi = !da.contains(con);
			if (moi) s.getAsJsonArray("da").add(con);
			s.addProperty("truot", moi ? 0 : truot + 1);
			k.ghi();
			Chu.chat(p, "Cá con ra đời: " + LuatBeCa.moTa(con) + (moi ? ". Kiểu màu mới!" : "."), ChatFormatting.AQUA);
			if (moi && k.tranGio(p, "moi", 1, k.nguyen("moi_gio", 4)) > 0) k.qua(p, "nl:tro_canh", k.nguyen("tro", 3));
		}
	}
}

/** Phần đụng game của bể cá: sổ từng người, khối quanh bể, túi đồ. */
final class BeCaCanh {
	static JsonObject cua(KhungCoChe k, ServerPlayer p) {
		JsonObject s = k.soTheGioi();
		if (!s.has(p.getStringUUID())) {
			JsonObject moi = new JsonObject();
			moi.add("ca", new JsonArray());
			moi.add("da", new JsonArray());
			s.add(p.getStringUUID(), moi);
		}
		return s.getAsJsonObject(p.getStringUUID());
	}

	static Set<String> da(JsonObject s) {
		Set<String> ra = new HashSet<>();
		s.getAsJsonArray("da").forEach(e -> ra.add(e.getAsString()));
		return ra;
	}

	static boolean gan(ServerPlayer p, JsonObject s) {
		return s.has("x") && s.get("chieu").getAsString().equals(p.level().dimension().identifier().toString()) && p.blockPosition().distSqr(new BlockPos(s.get("x").getAsInt(), s.get("y").getAsInt(), s.get("z").getAsInt())) <= 64;
	}

	static boolean laKinhBe(ServerLevel w, BlockPos o) {
		if (!BuiltInRegistries.BLOCK.getKey(w.getBlockState(o).getBlock()).getPath().endsWith("glass")) return false;
		for (var h : net.minecraft.core.Direction.values()) if (w.isWaterAt(o.relative(h))) return true;
		return false;
	}

	static int diem(ServerLevel w, JsonObject s, int r) {
		BlockPos o = new BlockPos(s.get("x").getAsInt(), s.get("y").getAsInt(), s.get("z").getAsInt());
		Set<String> loai = new HashSet<>(), mau = new HashSet<>();
		int nuoc = 0;
		for (BlockPos q : BlockPos.betweenClosed(o.offset(-r, -r, -r), o.offset(r, r, r))) {
			BlockState t = w.getBlockState(q);
			if (w.isWaterAt(q)) nuoc++;
			if (t.is(Blocks.SEAGRASS) || t.is(Blocks.TALL_SEAGRASS)) loai.add("co");
			else if (t.is(Blocks.KELP) || t.is(Blocks.KELP_PLANT)) loai.add("tao");
			else if (t.is(Blocks.SEA_PICKLE)) loai.add("dua");
			else if (t.is(Blocks.LILY_PAD)) loai.add("sung");
			else if (t.is(BlockTags.CORALS) || t.is(BlockTags.CORAL_BLOCKS) || t.is(BlockTags.WALL_CORALS)) loai.add("sanho");
		}
		s.getAsJsonArray("ca").forEach(e -> mau.add(e.getAsString().substring(0, e.getAsString().lastIndexOf(','))));
		return LuatBeCa.diemBe(loai.size(), mau.size(), nuoc);
	}

	static boolean co(ServerPlayer p, Item mon) {
		for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).is(mon)) return true;
		return false; // cùng phạm vi với lay, không thì cầm cỏ biển tay phụ là cá đẻ không tốn gì
	}

	static boolean lay(ServerPlayer p, Item mon) {
		for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).is(mon)) {
			p.getInventory().removeItem(i, 1);
			return true;
		}
		return false;
	}

	static ItemStack xoCa(String c) {
		int[] x = LuatBeCa.so(c);
		ItemStack s = new ItemStack(Items.TROPICAL_FISH_BUCKET);
		s.set(DataComponents.TROPICAL_FISH_BASE_COLOR, DyeColor.byId(x[0]));
		s.set(DataComponents.TROPICAL_FISH_PATTERN_COLOR, DyeColor.byId(x[1]));
		s.set(DataComponents.TROPICAL_FISH_PATTERN, TropicalFish.Pattern.values()[x[2]]);
		return s;
	}
}

/** Phần tính của bể cá, không đụng game. */
final class LuatBeCa {
	private static final String[] MAU = {"trắng", "cam", "đỏ tía", "lam nhạt", "vàng", "xanh mạ", "hồng", "xám", "xám nhạt", "lục lam", "tím", "lam", "nâu", "xanh lá", "đỏ", "đen"};

	/** Một con cá ghi là "nền,vân,kiểu". */
	static String ma(int[] c) {
		return c[0] + "," + c[1] + "," + c[2];
	}

	static int[] so(String c) {
		String[] x = c.split(",");
		return new int[] {Integer.parseInt(x[0]), Integer.parseInt(x[1]), Integer.parseInt(x[2])};
	}

	static String moTa(String c) {
		int[] x = so(c);
		return "nền " + MAU[x[0]] + ", vân " + MAU[x[1]] + ", dáng " + (x[2] + 1);
	}

	/** Con lấy nền của mẹ, vân của bố, dáng của một trong hai; có thể đột biến một màu. batBuoc: chưa ra kiểu mới quá lâu thì ép ra kiểu chưa gặp. */
	static int[] lai(int[] me, int[] bo, double[] rut, double dotBien, boolean batBuoc, Set<String> da) {
		int[] con = {me[0], bo[1], rut[0] < 0.5 ? me[2] : bo[2]};
		if (rut[1] < dotBien) con[rut[2] < 0.5 ? 0 : 1] = (int) (rut[3] * 16);
		if (batBuoc && da.contains(ma(con))) for (int i = 0, tu = (int) (rut[3] * 256); i < 256; i++) {
			int[] thu = {(tu + i) % 256 / 16, (tu + i) % 16, con[2]};
			if (!da.contains(ma(thu))) return thu;
		}
		return con;
	}

	/** Điểm đẹp tối đa 14: mỗi loại trang trí 2 (tối đa 4 loại), mỗi cặp màu cá 1 (tối đa 4), đủ 8 khối nước thêm 2. */
	static int diemBe(int loaiTrangTri, int mauCa, int nuoc) {
		return Math.min(loaiTrangTri, 4) * 2 + Math.min(mauCa, 4) + (nuoc >= 8 ? 2 : 0);
	}

	static String hang(int diem) {
		return diem >= 10 ? "Bể đẹp" : diem >= 5 ? "Bể dễ nhìn" : "Bể còn trống trải";
	}
}
