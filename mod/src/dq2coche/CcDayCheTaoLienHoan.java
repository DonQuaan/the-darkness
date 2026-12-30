package dq2coche;

import com.google.gson.*;
import dq2nen.*;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.phys.*;

/** Dây chế tạo: bàn tự chế nhớ công thức, làm theo đơn từ thùng đặt trên nó và trả hàng vào thùng đặt dưới, mỗi bàn một mẻ mỗi nhịp. */
public final class CcDayCheTaoLienHoan implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int nhip = k.nguyen("tick_moi_me", 100), moiNguoi = k.nguyen("ban_moi_nguoi", 2), tong = k.nguyen("ban_toi_da", 12);
		int goi = k.nguyen("me_moi_don", 16), donToiDa = k.nguyen("don_toi_da", 256), tran = k.nguyen("tran_gio", 128);
		k.moiNhip(nhip, s -> {
			for (var e : ban(k).entrySet()) {
				JsonObject b = e.getValue().getAsJsonObject();
				ServerPlayer p = s.getPlayerList().getPlayer(UUID.fromString(b.get("chu").getAsString()));
				if (p == null || b.get("don").getAsInt() <= 0) continue;
				String ket = lam(k, p, b, tran);
				if (!ket.isEmpty() && !ket.equals(b.get("ket").getAsString())) k.nhanh(p, "Dây chế tạo đang chờ: " + ket + ".", ChatFormatting.YELLOW);
				b.addProperty("ket", ket);
				if (!ket.isEmpty()) continue;
				if (b.get("don").getAsInt() == 0) k.nhanh(p, "Dây chế tạo đã làm xong đơn.", ChatFormatting.GREEN);
				k.ghi();
			}
		});
		k.trang("minecraft:crafter", (p, man) -> {
			man.them(Khoi.dong("Xếp mẫu công thức vào bàn tự chế, nhìn vào bàn rồi bấm nhận, xong lấy mẫu ra. Thùng trên bàn là nguyên liệu, thùng dưới nhận hàng."));
			man.them(Khoi.the("Tối đa " + moiNguoi + " bàn, một mẻ mỗi " + nhip / 20 + " giây, " + tran + " mẻ mỗi giờ chơi.").nut("nhan", "Nhận công thức ở bàn đang nhìn"));
			for (var e : ban(k).entrySet()) {
				JsonObject b = e.getValue().getAsJsonObject();
				if (!cuaToi(p, b)) continue;
				String ket = b.get("ket").getAsString();
				man.them(Khoi.muc("Bàn " + BlockPos.of(b.get("o").getAsLong()).toShortString() + ": còn " + b.get("don").getAsInt() + " mẻ, đã làm " + b.get("lam").getAsInt() + (ket.isEmpty() ? "" : ", đang chờ vì " + ket))
					.mon(b.get("ra").getAsString()).nut("them:" + e.getKey(), "Đặt thêm " + goi + " mẻ").nut("dung:" + e.getKey(), "Dừng").nut("bo:" + e.getKey(), "Bỏ bàn"));
				canMoi(mau(b)).forEach((id, so) -> man.them(Khoi.muc("Mỗi mẻ lấy " + so + " món này").mon(id)));
			}
		}, (p, nut) -> {
			if (Guc.dangGuc(p)) return;
			JsonObject ds = ban(k);
			String khoa = nut.substring(nut.indexOf(':') + 1);
			if (nut.equals("nhan")) nhan(p, ds, moiNguoi, tong);
			else if (ds.get(khoa) instanceof JsonObject b && cuaToi(p, b)) {
				if (nut.startsWith("them:")) b.addProperty("don", themDon(b.get("don").getAsInt(), goi, donToiDa));
				else if (nut.startsWith("dung:")) b.addProperty("don", 0);
				else if (nut.startsWith("bo:")) ds.remove(khoa);
				b.addProperty("ket", ""); // đơn đã đổi thì lý do chờ cũ hết đúng
			}
			k.ghi();
			k.moTrang(p);
		});
	}

	private static void nhan(ServerPlayer p, JsonObject ds, int moiNguoi, int tong) {
		ServerLevel w = p.level();
		if (!(p.pick(8, 1, false) instanceof BlockHitResult h) || h.getType() != HitResult.Type.BLOCK || !(w.getBlockEntity(h.getBlockPos()) instanceof CrafterBlockEntity be) || !p.mayBuild() || !w.mayInteract(p, h.getBlockPos())) {
			Chu.chat(p, "Nhìn thẳng vào một bàn tự chế của mình.", ChatFormatting.YELLOW);
			return;
		}
		String khoa = w.dimension().identifier() + "|" + h.getBlockPos().asLong();
		JsonObject cu = ds.getAsJsonObject(khoa);
		long cua = ds.entrySet().stream().filter(e -> cuaToi(p, e.getValue().getAsJsonObject())).count();
		if (cu != null ? !cuaToi(p, cu) : cua >= moiNguoi || ds.size() >= tong) { Chu.chat(p, "Bàn này không nhận thêm được: đã có chủ hoặc hết suất bàn.", ChatFormatting.YELLOW); return; }
		JsonArray mau = new JsonArray();
		List<ItemStack> luoi = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			ItemStack s = be.getItem(i);
			mau.add(thuong(s) ? BuiltInRegistries.ITEM.getKey(s.getItem()).toString() : "");
			luoi.add(thuong(s) ? s.copyWithCount(1) : ItemStack.EMPTY);
		}
		CraftingInput vao = CraftingInput.of(3, 3, luoi);
		var ct = w.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, vao, w);
		if (luoi.stream().filter(x -> !x.isEmpty()).count() != be.getItems().stream().filter(x -> !x.isEmpty()).count() || ct.isEmpty() || ct.get().value().assemble(vao).isEmpty()) { Chu.chat(p, "Mẫu trong bàn chưa thành công thức nào. Đồ đã đặt tên hay phù phép không dùng làm mẫu được.", ChatFormatting.YELLOW); return; }
		JsonObject b = new JsonObject();
		b.addProperty("chu", p.getStringUUID());
		b.addProperty("chieu", w.dimension().identifier().toString());
		b.addProperty("o", h.getBlockPos().asLong());
		b.add("mau", mau);
		b.addProperty("ra", BuiltInRegistries.ITEM.getKey(ct.get().value().assemble(vao).getItem()).toString());
		b.addProperty("don", 0);
		b.addProperty("lam", 0);
		b.addProperty("ket", "");
		ds.add(khoa, b);
		Chu.chat(p, "Đã nhớ công thức. Lấy mẫu ra được rồi, giờ đặt đơn trong Sổ.", ChatFormatting.GREEN);
	}

	/** Làm một mẻ; rỗng là xong, không thì là lý do phải chờ. Thử trên bản sao nên không đủ chỗ hay thiếu đồ thì hai thùng giữ nguyên. */
	private static String lam(KhungCoChe k, ServerPlayer p, JsonObject b, int tran) {
		ServerLevel w = CcTuyenGoongChoHangGiua.chieu(p.level().getServer(), b);
		BlockPos o = BlockPos.of(b.get("o").getAsLong());
		if (w == null || !w.isLoaded(o)) return "vùng có bàn chưa được nạp";
		if (!w.getBlockState(o).is(Blocks.CRAFTER)) return "bàn tự chế không còn";
		Container tren = CcTuyenGoongChoHangGiua.kho(w, o.above()), duoi = CcTuyenGoongChoHangGiua.kho(w, o.below());
		if (tren == null || duoi == null) return "thiếu thùng trên hoặc dưới bàn";
		if (!CcTuyenGoongChoHangGiua.moDuoc(p, w, o.above()) || !CcTuyenGoongChoHangGiua.moDuoc(p, w, o.below())) return "thùng đang khoá";
		SimpleContainer vao = CcTuyenGoongChoHangGiua.banSao(tren), ra = CcTuyenGoongChoHangGiua.banSao(duoi);
		List<ItemStack> luoi = new ArrayList<>();
		for (String id : mau(b)) {
			ItemStack lay = ItemStack.EMPTY;
			for (int i = 0; !id.isEmpty() && lay.isEmpty() && i < vao.getContainerSize(); i++)
				if (thuong(vao.getItem(i)) && BuiltInRegistries.ITEM.getKey(vao.getItem(i).getItem()).toString().equals(id)) lay = vao.getItem(i).split(1);
			if (!id.isEmpty() && lay.isEmpty()) return "thùng trên thiếu nguyên liệu";
			luoi.add(lay);
		}
		CraftingInput in = CraftingInput.of(3, 3, luoi);
		var ct = w.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, in, w);
		if (ct.isEmpty()) return "công thức không còn dùng được";
		ItemStack mon = ct.get().value().assemble(in);
		if (mon.isEmpty()) return "công thức không còn dùng được";
		quantri.OKetQua.vuaCheTao(mon, luoi); // giáp ra từ dây cũng có dòng như làm bằng bàn tự chế thường
		mon.onCraftedBySystem(w);
		if (!ra.addItem(mon).isEmpty()) return "thùng dưới đã đầy";
		for (ItemStack du : ct.get().value().getRemainingItems(in)) if (!du.isEmpty() && !ra.addItem(du).isEmpty()) return "thùng dưới đã đầy";
		if (k.tranGio(p, "me", 1, tran) == 0) return "đã đủ mẻ cho giờ chơi này";
		CcTuyenGoongChoHangGiua.chep(vao, tren);
		CcTuyenGoongChoHangGiua.chep(ra, duoi);
		b.addProperty("don", b.get("don").getAsInt() - 1);
		b.addProperty("lam", b.get("lam").getAsInt() + 1);
		return "";
	}

	private static boolean thuong(ItemStack s) { return !s.isEmpty() && ItemStack.isSameItemSameComponents(s, new ItemStack(s.getItem())); }
	private static boolean cuaToi(ServerPlayer p, JsonObject b) { return b.get("chu").getAsString().equals(p.getStringUUID()); }
	private static List<String> mau(JsonObject b) { return b.getAsJsonArray("mau").asList().stream().map(JsonElement::getAsString).toList(); }
	private static JsonObject ban(KhungCoChe k) { if (!k.soTheGioi().has("ban")) k.soTheGioi().add("ban", new JsonObject()); return k.soTheGioi().getAsJsonObject("ban"); }
	static int themDon(int cu, int them, int toiDa) { return Math.min(toiDa, Math.max(0, cu) + them); }

	/** Mỗi mẻ cần bao nhiêu món mỗi loại, theo mẫu chín ô. */
	static Map<String, Integer> canMoi(List<String> mau) {
		Map<String, Integer> ra = new LinkedHashMap<>();
		for (String id : mau) if (!id.isEmpty()) ra.merge(id, 1, Integer::sum);
		return ra;
	}
}
