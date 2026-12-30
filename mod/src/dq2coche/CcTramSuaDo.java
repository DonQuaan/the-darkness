package dq2coche;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import dq2nen.*;
import dqchung.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.Prediction;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;

/** Trạm sửa đồ: gửi món mòn ở đá mài, trả trước bằng điểm kinh nghiệm hoặc vật liệu, trạm sửa dần theo giờ chơi. Món nằm trong sổ, không mất. */
public final class CcTramSuaDo implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int soO = k.nguyen("o_moi_nguoi", 2), toc = k.nguyen("do_ben_moi_phut", 80), tran = k.nguyen("tran_gio", 4);
		double gia = k.so("xp_moi_do_ben", 0.5);
		k.dungKhoi((p, tay, hit) -> {
			ItemStack cam = p.getMainHandItem(); // cầm thứ khác (khối để đặt...) thì nhường cú bấm cho game
			if (tay != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !(cam.isEmpty() || cam.isDamaged()) || !p.level().getBlockState(hit.getBlockPos()).is(Blocks.GRINDSTONE)) return InteractionResult.PASS;
			k.nho(p, "da", () -> new long[1])[0] = hit.getBlockPos().asLong();
			k.moTrang(p);
			return InteractionResult.SUCCESS;
		});
		k.trang("minecraft:grindstone", (p, man) -> {
			boolean gan = oTram(k, p);
			man.them(Khoi.dong("Cúi bấm vào đá mài, tay không hoặc cầm món mòn, để gửi hay lấy đồ. Trạm sửa " + toc + " độ bền mỗi phút chơi, giữ " + soO + " món, nhận " + tran + " lần gửi mỗi giờ chơi."));
			JsonArray ds = cua(k, p);
			for (int i = 0; i < ds.size(); i++) {
				JsonObject x = ds.get(i).getAsJsonObject();
				int can = x.get("can").getAsInt(), da = daSua(gio(p) - x.get("tu").getAsLong(), toc, can);
				String id = BuiltInRegistries.ITEM.getKey(doc(p, x).getItem()).toString();
				man.them(Khoi.thanh("Đã sửa " + da + "/" + can + " độ bền" + (da < can ? ", còn khoảng " + ((can - da + toc - 1) / toc) + " phút chơi" : ", xong rồi"), (double) da / can).mon(id));
				if (gan) man.them(Khoi.muc(da < can ? "Lấy sớm thì được trả lại phần công chưa làm" : "Món đã sẵn sàng").mon(id).nut("lay:" + i, "Lấy"));
			}
			ItemStack cam = p.getMainHandItem();
			if (!gan || ds.size() >= soO) return;
			if (!cam.isDamaged()) man.them(Khoi.dong("Cầm món đã mòn rồi mở lại trạm để gửi."));
			else man.them(Khoi.the("Món đang cầm mòn " + cam.getDamageValue() + " độ bền")
				.nut("xp", "Trả " + giaXp(cam.getDamageValue(), gia) + " điểm kinh nghiệm").nut("vl", "Trả " + donVi(cam.getDamageValue(), cam.getMaxDamage()) + " vật liệu"));
		}, (p, nut) -> {
			if (Guc.dangGuc(p)) return;
			if (!oTram(k, p)) {
				Chu.chat(p, "Lại gần rồi cúi bấm vào đá mài lần nữa.", ChatFormatting.YELLOW);
				return;
			}
			JsonArray ds = cua(k, p);
			ItemStack cam = p.getMainHandItem();
			if ((nut.equals("xp") || nut.equals("vl")) && cam.isDamaged() && ds.size() < soO) {
				boolean bangXp = nut.equals("xp");
				int can = cam.getDamageValue(), tra = bangXp ? giaXp(can, gia) : donVi(can, cam.getMaxDamage());
				Item vl = bangXp ? null : vatLieu(p, cam, tra);
				if (bangXp ? KinhNghiem.co(p) < tra : vl == null)
					Chu.chat(p, bangXp ? "Chưa đủ kinh nghiệm để trả công." : "Trong túi chưa đủ " + tra + " vật liệu sửa được món này.", ChatFormatting.YELLOW);
				else if (k.tranGio(p, "gui", 1, tran) == 0) Chu.chat(p, "Trạm đã nhận đủ đồ cho giờ chơi này.", ChatFormatting.YELLOW);
				else {
					JsonObject x = new JsonObject();
					x.add("mon", ItemStack.CODEC.encodeStart(p.registryAccess().createSerializationContext(JsonOps.INSTANCE), cam).getOrThrow());
					x.addProperty("can", can);
					x.addProperty("tu", gio(p));
					x.addProperty("tra", tra);
					if (bangXp) KinhNghiem.tru(p, tra);
					else {
						x.addProperty("vl", BuiltInRegistries.ITEM.getKey(vl).toString());
						for (int i = 0, con = tra; i < 36 && con > 0; i++) {
							ItemStack s = p.getInventory().getItem(i);
							if (s.getItem() == vl && thuong(s)) { int lay = Math.min(con, s.getCount()); s.shrink(lay); con -= lay; }
						}
					}
					p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
					ds.add(x);
					Chu.chat(p, "Trạm đã nhận món, cứ đi chơi tiếp rồi quay lại lấy.", ChatFormatting.GREEN);
				}
			} else if (nut.matches("lay:[0-9]") && nut.charAt(4) - '0' < ds.size()) {
				JsonObject x = ds.get(nut.charAt(4) - '0').getAsJsonObject();
				ItemStack s = doc(p, x);
				if (s.isEmpty()) return;
				int can = x.get("can").getAsInt(), da = daSua(gio(p) - x.get("tu").getAsLong(), toc, can), hoan = hoanLai(x.get("tra").getAsInt(), can, da);
				ds.remove(nut.charAt(4) - '0');
				s.setDamageValue(s.getDamageValue() - da);
				p.getInventory().placeItemBackInInventory(s, Prediction.SERVER_ONLY);
				if (hoan > 0 && !x.has("vl")) p.giveExperiencePoints(hoan);
				else if (hoan > 0) p.getInventory().placeItemBackInInventory(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(x.get("vl").getAsString())), hoan), Prediction.SERVER_ONLY);
			}
			k.ghi();
			k.moTrang(p);
		});
	}

	private static boolean oTram(KhungCoChe k, ServerPlayer p) { BlockPos o = BlockPos.of(k.nho(p, "da", () -> new long[1])[0]); return p.blockPosition().distSqr(o) <= 36 && p.level().getBlockState(o).is(Blocks.GRINDSTONE); }

	/** Loại vật liệu trong túi sửa được món này và đủ số; chỉ tính đồ thường, không đụng đồ đã đặt tên. */
	private static Item vatLieu(ServerPlayer p, ItemStack mon, int can) {
		var tui = p.getInventory();
		for (int i = 0; i < 36; i++) {
			ItemStack s = tui.getItem(i);
			if (!thuong(s) || !mon.isValidRepairItem(s)) continue;
			int co = 0;
			for (int j = 0; j < 36; j++) if (tui.getItem(j).getItem() == s.getItem() && thuong(tui.getItem(j))) co += tui.getItem(j).getCount();
			if (co >= can) return s.getItem();
		}
		return null;
	}

	private static boolean thuong(ItemStack s) { return !s.isEmpty() && ItemStack.isSameItemSameComponents(s, new ItemStack(s.getItem())); }
	private static long gio(ServerPlayer p) { return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)); }
	private static ItemStack doc(ServerPlayer p, JsonObject x) { return ItemStack.CODEC.parse(p.registryAccess().createSerializationContext(JsonOps.INSTANCE), x.get("mon")).result().orElse(ItemStack.EMPTY); }
	private static JsonArray cua(KhungCoChe k, ServerPlayer p) { String ten = "o." + p.getStringUUID(); if (!k.soTheGioi().has(ten)) k.soTheGioi().add(ten, new JsonArray()); return k.soTheGioi().getAsJsonArray(ten); }

	/** Độ bền đã sửa sau tick giờ chơi, không quá phần cần sửa. */
	static int daSua(long tick, int moiPhut, int can) { return (int) Math.max(0, Math.min(can, tick * moiPhut / 1200)); }
	static int giaXp(int mon, double moiDo) { return (int) Math.max(1, Math.ceil(mon * moiDo)); }
	/** Mỗi đơn vị vật liệu lo một phần tư độ bền tối đa, như đe. */
	static int donVi(int mon, int toiDa) { return (int) Math.max(1, Math.ceil(mon * 4.0 / Math.max(1, toiDa))); }
	static int hoanLai(int tra, int can, int da) { return can <= 0 ? 0 : (int) ((long) tra * Math.max(0, can - da) / can); }
}
