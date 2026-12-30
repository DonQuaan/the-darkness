package dq2coche;

import com.google.gson.*;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dq2nen.*;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.util.Prediction;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.*;

/** Tuyến goòng: hàng rời rương gửi, nằm trong sổ suốt đường đi rồi vào rương nhận khi vùng ấy đang nạp. Không giữ chunk. */
public final class CcTuyenGoongChoHangGiua implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int moiKhoi = k.nguyen("tick_moi_khoi", 4), itNhat = k.nguyen("it_nhat", 200), lauNhat = k.nguyen("lau_nhat", 12000), xaNhat = k.nguyen("xa_nhat", 3000), tran = k.nguyen("tran_gio", 12);
		k.moiNhip(40, s -> {
			for (var e : tuyen(k).entrySet()) {
				JsonObject t = e.getValue().getAsJsonObject();
				if (!t.has("hang") || s.overworld().getGameTime() < t.get("den").getAsLong()) continue;
				Container c = kho(chieu(s, t), BlockPos.of(t.get("b").getAsLong()));
				if (c == null) continue;
				var ops = s.registryAccess().createSerializationContext(JsonOps.INSTANCE);
				SimpleContainer thu = banSao(c);
				JsonArray hang = t.getAsJsonArray("hang"), con = xuong(thu, hang, ops);
				if (con.equals(hang)) continue; // rương đầy: đợi, không ghi và không báo lại
				chep(thu, c);
				if (con.isEmpty()) t.remove("hang");
				else t.add("hang", con);
				k.ghi();
				ServerPlayer p = s.getPlayerList().getPlayer(UUID.fromString(e.getKey()));
				if (p != null) k.nhanh(p, con.isEmpty() ? "Goòng hàng đã tới, đồ nằm trong rương nhận." : "Rương nhận đầy, goòng còn chờ để dỡ tiếp.", ChatFormatting.AQUA);
			}
		});
		k.trang("minecraft:chest_minecart", (p, man) -> {
			JsonObject t = cua(k, p);
			man.them(Khoi.dong("Nhìn vào rương hoặc thùng rồi đặt làm trạm gửi, trạm nhận. Đứng cạnh trạm gửi để chất hàng lên goòng. Tối đa " + tran + " chuyến mỗi giờ chơi."));
			man.them(Khoi.the("Trạm gửi: " + (t.has("a") ? BlockPos.of(t.get("a").getAsLong()).toShortString() : "chưa có")).nut("a", "Đặt trạm gửi đang nhìn"));
			man.them(Khoi.the("Trạm nhận: " + (t.has("b") ? BlockPos.of(t.get("b").getAsLong()).toShortString() : "chưa có")).nut("b", "Đặt trạm nhận đang nhìn"));
			if (!t.has("hang")) { man.them(Khoi.muc("Goòng đang rảnh.").nut("gui", "Gửi hàng").nut("dao", "Đảo chiều")); return; }
			long con = conGiay(p.level().getServer().overworld().getGameTime(), t.get("den").getAsLong());
			Khoi muc = Khoi.muc(t.getAsJsonArray("hang").size() + " chồng đồ, " + (con > 0 ? "còn " + con + " giây nữa tới" : "đã tới, chờ rương nhận có chỗ và được nạp"));
			man.them(con > 0 ? muc : muc.nut("do", "Dỡ vào túi (đứng gần trạm nhận)"));
		}, (p, nut) -> {
			if (Guc.dangGuc(p)) return;
			JsonObject t = cua(k, p);
			ServerLevel w = p.level();
			String o = w.dimension().identifier().toString();
			var ops = p.registryAccess().createSerializationContext(JsonOps.INSTANCE);
			boolean ranh = !t.has("hang"), du2 = t.has("a") && t.has("b"), dayChieu = t.has("chieu") && t.get("chieu").getAsString().equals(o);
			if (!ranh && !nut.equals("do")) Chu.chat(p, "Goòng đang chở hàng, đợi dỡ xong đã.", ChatFormatting.YELLOW);
			else if ((nut.equals("gui") || nut.equals("dao")) && !du2) Chu.chat(p, "Đặt đủ trạm gửi và trạm nhận trước đã.", ChatFormatting.YELLOW);
			else if (nut.equals("gui") && !dayChieu) Chu.chat(p, "Hai trạm nằm ở thế giới khác, qua đó mà gửi.", ChatFormatting.YELLOW);
			else if (nut.equals("a") || nut.equals("b")) {
				if (!(p.pick(8, 1, false) instanceof BlockHitResult h) || h.getType() != HitResult.Type.BLOCK || !p.mayBuild() || !w.mayInteract(p, h.getBlockPos()) || kho(w, h.getBlockPos()) == null || !moDuoc(p, w, h.getBlockPos()))
					Chu.chat(p, "Nhìn thẳng vào một rương hoặc thùng của mình trong tầm tay.", ChatFormatting.YELLOW);
				else {
					if (!dayChieu) { t.remove("a"); t.remove("b"); }
					t.addProperty("chieu", o);
					t.addProperty(nut, h.getBlockPos().asLong());
				}
			} else if (nut.equals("dao")) {
				JsonElement a = t.get("a");
				t.add("a", t.get("b"));
				t.add("b", a);
			} else if (nut.equals("gui")) {
				BlockPos a = BlockPos.of(t.get("a").getAsLong()), b = BlockPos.of(t.get("b").getAsLong());
				Container c = kho(w, a);
				double cach = Math.sqrt(a.distSqr(b));
				if (c == null || c.isEmpty() || a.equals(b) || cach > xaNhat || p.blockPosition().distSqr(a) > 64 || !moDuoc(p, w, a))
					Chu.chat(p, "Chưa gửi được: đứng cạnh trạm gửi, rương phải có đồ và hai trạm cách nhau không quá " + xaNhat + " khối.", ChatFormatting.YELLOW);
				else if (k.tranGio(p, "chuyen", 1, tran) == 0) Chu.chat(p, "Goòng đã chạy đủ chuyến cho giờ chơi này.", ChatFormatting.YELLOW);
				else {
					JsonArray hang = chat(c, ops);
					long lau = thoiGian(cach, moiKhoi, itNhat, lauNhat);
					if (hang.isEmpty()) Chu.chat(p, "Mấy món trong rương không chở được.", ChatFormatting.YELLOW);
					else {
						t.add("hang", hang);
						t.addProperty("den", w.getServer().overworld().getGameTime() + lau);
						Chu.chat(p, "Goòng chở " + hang.size() + " chồng đồ đi, " + lau / 20 + " giây nữa tới.", ChatFormatting.GOLD);
					}
				}
			} else if (nut.equals("do") && !ranh && (!dayChieu || p.blockPosition().distSqr(BlockPos.of(t.get("b").getAsLong())) > 64)) Chu.chat(p, "Tới gần trạm nhận rồi mới dỡ được.", ChatFormatting.YELLOW);
			else if (nut.equals("do") && !ranh && w.getServer().overworld().getGameTime() >= t.get("den").getAsLong()) {
				JsonArray con = new JsonArray();
				for (JsonElement x : t.getAsJsonArray("hang")) ItemStack.CODEC.parse(ops, x).result().ifPresentOrElse(m -> p.getInventory().placeItemBackInInventory(m, Prediction.SERVER_ONLY), () -> con.add(x));
				if (con.isEmpty()) t.remove("hang");
				else t.add("hang", con);
			}
			k.ghi();
			k.moTrang(p);
		});
	}

	/** Chất tối đa 27 chồng lên goòng; chồng nào không ghi lại được thì nằm yên trong rương, không mất. */
	static JsonArray chat(Container c, DynamicOps<JsonElement> ops) {
		JsonArray hang = new JsonArray();
		for (int i = 0; i < c.getContainerSize() && hang.size() < 27; i++) {
			int o = i;
			if (!c.getItem(o).isEmpty()) ItemStack.CODEC.encodeStart(ops, c.getItem(o)).result().ifPresent(x -> { hang.add(x); c.setItem(o, ItemStack.EMPTY); });
		}
		c.setChanged();
		return hang;
	}

	/** Dỡ vào bản sao của rương nhận; trả phần còn nằm lại trên goòng (hết chỗ, hoặc món không đọc được). */
	static JsonArray xuong(SimpleContainer thu, JsonArray hang, DynamicOps<JsonElement> ops) {
		JsonArray con = new JsonArray();
		for (JsonElement x : hang) {
			ItemStack mon = ItemStack.CODEC.parse(ops, x).result().orElse(null);
			ItemStack du = mon == null ? null : thu.addItem(mon);
			if (du == null) con.add(x);
			else if (!du.isEmpty()) con.add(ItemStack.CODEC.encodeStart(ops, du).getOrThrow());
		}
		return con;
	}

	/** Rương hoặc thùng đang nạp tại chỗ này; null khi không phải, hoặc còn là rương kho báu chưa ai mở. */
	static Container kho(ServerLevel w, BlockPos o) {
		if (w == null || !w.isLoaded(o) || conKhoBau(w, o)) return null;
		BlockState s = w.getBlockState(o);
		if (!(s.getBlock() instanceof ChestBlock c)) return w.getBlockEntity(o) instanceof BarrelBlockEntity b ? b : null;
		if (s.getValue(ChestBlock.TYPE) != ChestType.SINGLE && conKhoBau(w, ChestBlock.getConnectedBlockPos(o, s))) return null;
		return ChestBlock.getContainer(c, s, w, o, true);
	}

	/** Rương có khoá thì chỉ người mở được bằng tay mới dùng được. */
	static boolean moDuoc(ServerPlayer p, ServerLevel w, BlockPos o) { return !(w.getBlockEntity(o) instanceof BaseContainerBlockEntity b) || b.canOpen(p); }
	private static boolean conKhoBau(ServerLevel w, BlockPos o) { return w.getBlockEntity(o) instanceof RandomizableContainerBlockEntity r && r.getLootTable() != null; }
	static SimpleContainer banSao(Container c) { SimpleContainer s = new SimpleContainer(c.getContainerSize()); for (int i = 0; i < c.getContainerSize(); i++) s.setItem(i, c.getItem(i).copy()); return s; }
	static void chep(SimpleContainer s, Container c) { for (int i = 0; i < c.getContainerSize(); i++) c.setItem(i, s.getItem(i)); c.setChanged(); }
	static ServerLevel chieu(MinecraftServer s, JsonObject t) { return s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(t.get("chieu").getAsString()))); }
	private static JsonObject tuyen(KhungCoChe k) { if (!k.soTheGioi().has("tuyen")) k.soTheGioi().add("tuyen", new JsonObject()); return k.soTheGioi().getAsJsonObject("tuyen"); }
	private static JsonObject cua(KhungCoChe k, ServerPlayer p) { if (!tuyen(k).has(p.getStringUUID())) tuyen(k).add(p.getStringUUID(), new JsonObject()); return tuyen(k).getAsJsonObject(p.getStringUUID()); }

	/** Số tick goòng đi quãng cach, không nhanh hơn itNhat và không lâu hơn lauNhat. */
	static long thoiGian(double cach, int moiKhoi, int itNhat, int lauNhat) { return Math.max(itNhat, Math.min(lauNhat, Math.round(cach * moiKhoi))); }
	static long conGiay(long nay, long den) { return Math.max(0, (den - nay + 19) / 20); }
}
