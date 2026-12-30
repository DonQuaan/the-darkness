package dq2coche;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * Tượng chiến công: đạt mốc lớn thì chụp lại dáng đồ đúng lúc đó, rồi dựng tượng hình người mang da mình ở chỗ tự chọn (mỗi người một tượng).
 * Đồ trên tượng chỉ giữ hình, tượng bất tử nên không lấy được gì. Sổ thế giới: "chup" {người: {mốc: đồ}}, "tuong" {người: {id, o, w}}.
 */
public final class CcTuongChienCong implements CoChe {
	private KhungCoChe k;

	@Override
	public void mo(KhungCoChe khung) {
		k = khung;
		int nhieu = k.nguyen("boss_nhieu", 10), quai = k.nguyen("quai", 1000);
		k.bossHa((s, ma, cong, dau, raid) -> {
			for (UUID u : cong) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) {
				for (String moc : LuatTuong.mocBoss(HoSo.congSo(p, k.khoa("boss"), 1), nhieu)) chup(p, moc);
			}
		});
		k.raidThang((s, ai) -> {
			for (UUID u : ai) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) chup(p, "raid");
		});
		k.moiNguoi(100, p -> { if (HoSo.docSo(p, "raid2.tang") > 0) chup(p, "raid"); }); // raid mới không phát sự kiện, chỉ ghi tầng đã thắng
		k.haQuai((p, e, s) -> { if (CcXuongGiaCongTheoGio.laDich(e) && HoSo.congSo(p, k.khoa("ha"), 1) >= quai) chup(p, "quai"); });
		k.trang("minecraft:armor_stand", this::ve, (p, nut) -> {
			if (nut.equals("do")) go(p);
			else if (nut.startsWith("dung:") && muc(p, "chup").has(nut.substring(5))) dung(p, nut.substring(5));
			k.moTrang(p);
		});
	}

	private void ve(ServerPlayer p, Man man) {
		man.them(Khoi.the("Đứng ở sảnh, quay mặt về hướng muốn tượng nhìn, rồi chọn khoảnh khắc để dựng. Mỗi người một tượng.").mau("gold"));
		for (String moc : LuatTuong.DS) {
			boolean co = muc(p, "chup").has(moc);
			Khoi muc = Khoi.muc(LuatTuong.ten(moc) + (co ? "" : " (chưa đạt)")).mon(co ? "minecraft:armor_stand" : "minecraft:gray_dye");
			if (co) muc.nut("dung:" + moc, "Dựng ở đây");
			man.them(muc);
		}
		if (muc(p, "tuong").has("id")) man.nut("do", "Dỡ tượng đang đứng");
	}

	private void chup(ServerPlayer p, String moc) {
		JsonObject so = muc(p, "chup");
		if (so.has(moc) || !p.isAlive()) return; // đã chết thì đồ rơi hết, để dành lần đạt sau
		so.add(moc, HinhTuong.chup(p));
		k.ghi();
		Chu.chat(p, "Đã chụp khoảnh khắc: " + LuatTuong.ten(moc) + ". Vào Sổ Thắp Đêm để dựng tượng.", ChatFormatting.GOLD);
	}

	private void dung(ServerPlayer p, String moc) {
		ServerLevel w = p.level();
		if (Guc.dangGuc(p) || !p.onGround() || w.dimension().identifier().toString().equals("thapdem:san")) {
			Chu.chat(p, "Đứng vững trên nền ở ngoài sân đấu rồi dựng.", ChatFormatting.YELLOW);
			return;
		}
		if (!k.hoi(p, "dung", 100)) {
			Chu.chat(p, "Vừa dựng xong. Đợi vài giây rồi hãy dựng lại.", ChatFormatting.YELLOW);
			return;
		}
		if (!go(p)) return;
		Mannequin e = HinhTuong.tao(p, muc(p, "chup").getAsJsonObject(moc), LuatTuong.ten(moc));
		if (e == null || !w.addFreshEntity(e)) return;
		JsonObject ghi = muc(p, "tuong");
		ghi.addProperty("id", e.getUUID().toString());
		ghi.addProperty("o", p.blockPosition().asLong());
		ghi.addProperty("w", w.dimension().identifier().toString());
		k.ghi();
		Chu.chat(p, "Tượng của bạn đã đứng đây.", ChatFormatting.GOLD);
	}

	/** Dỡ tượng đang đứng; false khi nó ở chỗ chưa nạp nên chưa dỡ được (không dựng thêm để khỏi thành hai tượng). */
	private boolean go(ServerPlayer p) {
		JsonObject ghi = muc(p, "tuong");
		if (!ghi.has("id")) return true;
		BlockPos o = BlockPos.of(ghi.get("o").getAsLong());
		ServerLevel w = null;
		for (ServerLevel x : p.level().getServer().getAllLevels()) if (x.dimension().identifier().toString().equals(ghi.get("w").getAsString())) w = x;
		Entity e = w == null ? null : w.getEntityInAnyDimension(UUID.fromString(ghi.get("id").getAsString()));
		if (e != null) e.discard();
		else if (w != null && !(w.areEntitiesLoaded(ChunkPos.pack(o)) && w.isPositionEntityTicking(o))) {
			Chu.chat(p, "Tượng cũ còn đứng ở " + o.toShortString() + (w == p.level() ? "" : " bên chiều khác") + ". Tới gần đó rồi bấm lại.", ChatFormatting.YELLOW);
			return false;
		}
		for (String x : List.of("id", "o", "w")) ghi.remove(x);
		k.ghi();
		return true;
	}

	/** Phần sổ của người này trong nhánh "chup" hoặc "tuong". */
	private JsonObject muc(ServerPlayer p, String nhanh) {
		if (!k.soTheGioi().has(nhanh)) k.soTheGioi().add(nhanh, new JsonObject());
		JsonObject a = k.soTheGioi().getAsJsonObject(nhanh);
		if (!a.has(p.getStringUUID())) a.add(p.getStringUUID(), new JsonObject());
		return a.getAsJsonObject(p.getStringUUID());
	}
}

/** Phần đụng game của tượng: chụp đồ, dựng hình người. */
final class HinhTuong {
	private static final List<EquipmentSlot> CHO = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND);

	/** Đồ đang mặc và cầm, dạng {chỗ: món}. */
	static JsonObject chup(ServerPlayer p) {
		JsonObject dang = new JsonObject();
		var ops = p.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		for (EquipmentSlot o : CHO) {
			ItemStack s = p.getItemBySlot(o);
			if (!s.isEmpty()) ItemStack.CODEC.encodeStart(ops, hinh(s)).result().ifPresent(j -> dang.add(o.getName(), j));
		}
		return dang;
	}

	/** Hình người đứng tại chỗ p, quay theo p, mang da của p và đồ trong dang; chưa thêm vào thế giới. */
	static Mannequin tao(ServerPlayer p, JsonObject dang, String chuTich) {
		ServerLevel w = p.level();
		Mannequin e = EntityTypes.MANNEQUIN.create(w, EntitySpawnReason.COMMAND);
		if (e == null) return null;
		CompoundTag t = new CompoundTag();
		t.putBoolean("immovable", true);
		t.putBoolean("hide_description", true);
		e.load(TagValueInput.create(ProblemReporter.DISCARDING, w.registryAccess(), t)); // load đặt lại mọi thứ nên đứng trước
		e.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(p.getGameProfile()));
		e.setPermanentlyInvulnerable(true);
		e.setSilent(true);
		e.setNoGravity(true);
		e.setCustomName(Component.literal(p.getScoreboardName() + ": " + chuTich));
		e.setCustomNameVisible(true);
		e.snapTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
		e.setYHeadRot(p.getYRot());
		e.setYBodyRot(p.getYRot());
		e.addTag("dq2.tuong");
		var ops = p.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		for (EquipmentSlot o : CHO) if (dang.has(o.getName())) ItemStack.CODEC.parse(ops, dang.get(o.getName())).result().ifPresent(s -> e.setItemSlot(o, s));
		return e;
	}

	/** Bản chỉ còn hình: kiểu món, mô hình, màu nhuộm, hoa văn giáp và ánh phù phép. */
	static ItemStack hinh(ItemStack s) {
		ItemStack r = new ItemStack(s.getItem());
		chep(s, r, DataComponents.ITEM_MODEL);
		chep(s, r, DataComponents.DYED_COLOR);
		chep(s, r, DataComponents.TRIM);
		chep(s, r, DataComponents.CUSTOM_MODEL_DATA);
		chep(s, r, DataComponents.BANNER_PATTERNS);
		chep(s, r, DataComponents.BASE_COLOR);
		chep(s, r, DataComponents.PROFILE);
		if (s.hasFoil()) r.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return r;
	}

	private static <T> void chep(ItemStack tu, ItemStack den, DataComponentType<T> loai) {
		T v = tu.get(loai);
		if (v != null) den.set(loai, v);
	}
}

/** Các mốc lớn. */
final class LuatTuong {
	static final List<String> DS = List.of("boss1", "boss_nhieu", "raid", "quai");

	static String ten(String moc) {
		return switch (moc) {
			case "boss1" -> "Lần đầu hạ boss";
			case "boss_nhieu" -> "Kẻ hạ nhiều boss";
			case "raid" -> "Thắng raid đầu tiên";
			default -> "Nghìn quái ngã xuống";
		};
	}

	/** Các mốc đã đủ sau n lần góp công; mốc chụp rồi thì bỏ qua, mốc lỡ lúc đã chết được chụp ở lần sau. */
	static List<String> mocBoss(long n, int nhieu) {
		return n >= nhieu ? List.of("boss1", "boss_nhieu") : n >= 1 ? List.of("boss1") : List.of();
	}
}
