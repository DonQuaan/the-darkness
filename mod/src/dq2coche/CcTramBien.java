package dq2coche;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelData;

/** Công trình đã dọn được nhóm nhận làm trạm: đi giữa các trạm, đặt chỗ hồi sinh, mỗi người một kho 9 ngăn. */
public final class CcTramBien implements CoChe {
	static final int NGAN = 9;
	private record Tram(String ten, int x, int y, int z, String chieu) {}

	@Override
	public void mo(KhungCoChe k) {
		int can = k.nguyen("can_ha", 12), toiDa = k.nguyen("tram_toi_da", 8), nghiDi = k.nguyen("nghi_di", 2400);
		Map<String, Integer> dem = new HashMap<>();
		k.dongServer(dem::clear);
		CcCongTrinhMangLoiNguyen.theoDoi(k, (p, o) -> {
			if (tram(k).has(o.khoa())) k.nhanh(p, "Trạm biên: mở Sổ Thắp Đêm để đi, nghỉ hoặc mở kho.", ChatFormatting.AQUA);
		});
		k.haQuai((p, e, nguon) -> {
			var o = CcCongTrinhMangLoiNguyen.dangO(k, p);
			if (o == null || !o.lon() || tram(k).has(o.khoa()) || !CcCongTrinhMangLoiNguyen.laQuai(e) || !o.hop().isInside(e.blockPosition())) return;
			if (dem.merge(o.khoa(), 1, Integer::sum) == can) Chu.chat(p, o.ten() + " đã dọn xong. Mở trang Trạm biên để nhận làm trạm.", ChatFormatting.GOLD);
		});
		k.trang("minecraft:lodestone", (p, man) -> {
			JsonObject ds = tram(k);
			var o = CcCongTrinhMangLoiNguyen.dangO(k, p);
			boolean oTram = o != null && ds.has(o.khoa());
			man.them(Khoi.dong("Đã lập " + ds.size() + "/" + toiDa + " trạm. Đứng trong một trạm thì đi trạm khác, nghỉ và mở kho được."));
			if (o != null && o.lon() && !oTram) man.them(daDon(o.khoa(), dem.getOrDefault(o.khoa(), 0), can) ? Khoi.muc(o.ten() + " đã dọn").nut("nhan", "Nhận làm trạm")
				: Khoi.dong("Muốn lập trạm ở đây thì hạ quái bên trong: " + dem.getOrDefault(o.khoa(), 0) + "/" + can + "."));
			for (var e : ds.entrySet()) {
				JsonObject t = e.getValue().getAsJsonObject();
				Khoi muc = Khoi.muc(Json2.chu(t, "ten", "Trạm") + " (" + Json2.nguyen(t, "x", 0) + ", " + Json2.nguyen(t, "z", 0) + ")");
				if (oTram) muc.nut(e.getKey().equals(o.khoa()) ? "bo" : "di:" + e.getKey(), e.getKey().equals(o.khoa()) ? "Bỏ trạm này" : "Đi tới");
				man.them(muc);
			}
			if (!oTram) return;
			man.them(Khoi.the("Giường trạm").nut("nghi", "Nghỉ và hồi sinh ở đây")).them(Khoi.the("Kho của riêng bạn").nut("cat", "Cất món đang cầm"));
			JsonArray kho = kho(k, p);
			for (int i = 0; i < kho.size(); i++) {
				ItemStack s = doc(p, kho.get(i));
				man.them(s.isEmpty() ? Khoi.muc("Một món không còn đọc được, kho vẫn giữ") : Khoi.muc(s.getCount() + " x " + Mon2.ten(s)).nut("lay:" + i, "Lấy"));
			}
		}, (p, nut) -> {
			var o = CcCongTrinhMangLoiNguyen.dangO(k, p);
			if (o == null || Guc.dangGuc(p)) return;
			JsonObject ds = tram(k);
			if (nut.equals("nhan")) {
				BlockPos c = choDung(p);
				if (!ds.has(o.khoa()) && o.lon() && p.onGround() && thoang(p.level(), c) && ds.size() < toiDa && daDon(o.khoa(), dem.getOrDefault(o.khoa(), 0), can))
					ds.add(o.khoa(), new Gson().toJsonTree(new Tram(o.ten(), c.getX(), c.getY(), c.getZ(), o.chieu().identifier().toString())));
				else Chu.chat(p, "Chưa lập trạm được: đứng giữa một ô nền chắc, dọn xong công trình và còn suất trạm.", ChatFormatting.YELLOW);
			} else if (!ds.has(o.khoa())) return;
			else if (nut.equals("bo")) ds.remove(o.khoa());
			else if (nut.startsWith("di:")) {
				if (ds.has(nut.substring(3))) di(k, p, ds.getAsJsonObject(nut.substring(3)), nghiDi);
				return;
			}
			else if (nut.equals("nghi")) {
				BlockPos c = choDung(p);
				if (!thoang(p.level(), c)) {
					Chu.chat(p, "Chỗ này không đủ thoáng để hồi sinh, bước sang ô khác rồi bấm lại.", ChatFormatting.YELLOW);
					return;
				}
				p.setRespawnPosition(new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(o.chieu(), c, p.getYRot(), 0), true), false);
				if (Nhip2.tuGiaoChien(p) >= 600 && k.hoi(p, "nghi", 6000)) p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
				Chu.chat(p, "Bạn sẽ hồi sinh ở trạm này cho tới khi ngủ giường khác.", ChatFormatting.AQUA);
			} else if (nut.equals("cat")) {
				ItemStack tay = p.getMainHandItem();
				if (tay.isEmpty() || kho(k, p).size() >= NGAN) k.nhanh(p, "Cầm món cần cất; kho có " + NGAN + " ngăn.", ChatFormatting.YELLOW);
				else {
					kho(k, p).add(ItemStack.CODEC.encodeStart(p.registryAccess().createSerializationContext(JsonOps.INSTANCE), tay).getOrThrow());
					p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				}
			} else if (nut.matches("lay:[0-8]") && nut.charAt(4) - '0' < kho(k, p).size()) {
				ItemStack s = doc(p, kho(k, p).get(nut.charAt(4) - '0'));
				if (!s.isEmpty()) {
					kho(k, p).remove(nut.charAt(4) - '0');
					p.getInventory().placeItemBackInInventory(s, Prediction.SERVER_ONLY);
				}
			}
			k.ghi();
			k.moTrang(p);
		});
	}

	private static void di(KhungCoChe k, ServerPlayer p, JsonObject t, int nghi) {
		ServerLevel w = p.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(Json2.chu(t, "chieu", "minecraft:overworld"))));
		BlockPos o = new BlockPos(Json2.nguyen(t, "x", 0), Json2.nguyen(t, "y", 0), Json2.nguyen(t, "z", 0));
		if (w == null || Nhip2.tuGiaoChien(p) < 600) k.nhanh(p, "Đang giao chiến thì chưa đi được.", ChatFormatting.YELLOW);
		else if (!thoang(w, o)) Chu.chat(p, "Chỗ đến bị chặn, mất nền hoặc ngập, chưa đi được.", ChatFormatting.YELLOW);
		else if (!k.hoi(p, "di", nghi)) k.nhanh(p, "Cột trạm còn nghỉ " + k.conHoi(p, "di") / 20 + " giây.", ChatFormatting.YELLOW);
		else p.teleportTo(w, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, Set.of(), p.getYRot(), p.getXRot(), false);
	}

	/** Độ cao ô đứng: trên phiến đá, thảm hay đất cày thì lấy ô ngay phía trên. */
	static int cao(double y) { return (int) Math.ceil(y - 1e-6); }

	private static BlockPos choDung(ServerPlayer p) { return new BlockPos(p.getBlockX(), cao(p.getY()), p.getBlockZ()); }

	/** Có nền, đủ chỗ cho một người và không ngập nước hay dung nham. */
	private static boolean thoang(ServerLevel w, BlockPos o) {
		return dac(w, o.below()) && !dac(w, o) && !dac(w, o.above()) && w.getFluidState(o).isEmpty() && w.getFluidState(o.above()).isEmpty();
	}

	private static boolean dac(ServerLevel w, BlockPos o) { return !w.getBlockState(o).getCollisionShape(w, o).isEmpty(); }

	/** Đã dọn: tự hạ đủ quái, hoặc việc trong công trình đã xong, hoặc đã gỡ lời nguyền ở đó. */
	static boolean daDon(String khoa, int ha, int can) { return ha >= can || SoTG.so("ctviec").has(khoa) || SoTG.so("cc_cong_trinh_mang_loi_nguyen").has(khoa); }

	private static JsonObject tram(KhungCoChe k) {
		if (!k.soTheGioi().has("tram")) k.soTheGioi().add("tram", new JsonObject());
		return k.soTheGioi().getAsJsonObject("tram");
	}

	private static JsonArray kho(KhungCoChe k, ServerPlayer p) {
		String ten = "kho." + p.getStringUUID();
		if (!k.soTheGioi().has(ten)) k.soTheGioi().add(ten, new JsonArray());
		return k.soTheGioi().getAsJsonArray(ten);
	}

	private static ItemStack doc(ServerPlayer p, JsonElement x) { return ItemStack.CODEC.parse(p.registryAccess().createSerializationContext(JsonOps.INSTANCE), x).result().orElse(ItemStack.EMPTY); }
}
