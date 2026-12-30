package dqboss;

import com.google.gson.JsonObject;
import dq2nen.He;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import org.jspecify.annotations.Nullable;

/** Đồ mặc và khối đeo của boss dữ liệu. Mã món, mã khối soát ngay lúc nạp; món thì dựng lúc boss ra vì viền giáp nằm trong sổ của thế giới. */
final class DlMac {
	/** Món ở một chỗ; nhuom âm là không nhuộm; vien: mã vật liệu và mã kiểu, null là không viền. */
	record Mon(EquipmentSlot cho, Item mon, int nhuom, @Nullable List<String> vien) {}

	private DlMac() {}

	static BiConsumer<Mob, RegistryAccess> mac(JsonObject o) {
		List<Mon> ds = doc(o);
		return (m, r) -> {
			for (Mon x : ds) LoaiBoss.mac(m, x.cho, dung(x, r));
		};
	}

	static List<Mon> doc(JsonObject o) {
		List<Mon> ra = new ArrayList<>();
		for (String cho : o.keySet()) {
			JsonObject x = o.getAsJsonObject(cho);
			String ma = x.get("mon").getAsString();
			Item mon = BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(ma)).orElseThrow(() -> new IllegalArgumentException("mac." + cho + ": khong co mon " + ma));
			List<String> vien = Json2.dsChu(x, "vien");
			if (!vien.isEmpty() && vien.size() != 2) throw new IllegalArgumentException("mac." + cho + ": vien phai la [vat lieu, kieu]");
			vien.forEach(Identifier::withDefaultNamespace); // ký tự sai thì lộ ngay lúc nạp
			ra.add(new Mon(EquipmentSlot.valueOf(cho), mon, x.has("nhuom") ? He.rgb(x.get("nhuom").getAsString()) : -1, vien.isEmpty() ? null : List.copyOf(vien)));
		}
		return List.copyOf(ra);
	}

	/** Viền không có trong thế giới (gói dữ liệu gỡ mất) thì món vẫn ra, chỉ thiếu viền. */
	static ItemStack dung(Mon x, HolderLookup.Provider so) {
		ItemStack s = LoaiBoss.mon(x.mon);
		if (x.nhuom >= 0) s.set(DataComponents.DYED_COLOR, new DyedItemColor(x.nhuom));
		if (x.vien != null) {
			var chat = so.lookup(Registries.TRIM_MATERIAL).flatMap(l -> l.get(khoa(Registries.TRIM_MATERIAL, x.vien.get(0))));
			var kieu = so.lookup(Registries.TRIM_PATTERN).flatMap(l -> l.get(khoa(Registries.TRIM_PATTERN, x.vien.get(1))));
			if (chat.isPresent() && kieu.isPresent()) s.set(DataComponents.TRIM, new ArmorTrim(chat.get(), kieu.get()));
		}
		return s;
	}

	private static <T> ResourceKey<T> khoa(ResourceKey<? extends Registry<T>> so, String ma) {
		return ResourceKey.create(so, Identifier.withDefaultNamespace(ma));
	}

	static List<LoaiBoss.TrangSuc> trangSuc(List<JsonObject> ds) {
		List<LoaiBoss.TrangSuc> ra = new ArrayList<>();
		for (JsonObject x : ds) {
			String khoi = x.get("khoi").getAsString();
			if (!BuiltInRegistries.BLOCK.containsKey(Identifier.withDefaultNamespace(khoi))) throw new IllegalArgumentException("trang_suc: khong co khoi " + khoi);
			ra.add(new LoaiBoss.TrangSuc(khoi, Json2.so(x, "lech", 0.8), Json2.so(x, "cao", -0.2), Json2.so(x, "co", 0.4)));
		}
		return List.copyOf(ra);
	}
}
