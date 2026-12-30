package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.Man;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

/** Chuồng vật nuôi: chăm cả chuồng bằng thức ăn trong túi, con nào đủ lần chăm thì cho sản vật, không phải giết. Điểm chăm ghi bằng thẻ trên con vật. */
public final class CcChuongVatNuoiChoSan implements CoChe {
	private record Giong(String loai, String ten, Item an, String tenAn, String sanVat, String tenSanVat) {}

	private static final List<Giong> GIONG = List.of(new Giong("sheep", "Cừu", Items.WHEAT, "lúa mì", "", "len"), new Giong("chicken", "Gà", Items.WHEAT_SEEDS, "hạt lúa mì", "minecraft:feather", "lông vũ"),
		new Giong("cat", "Mèo nhà", Items.COD, "cá tuyết sống", "minecraft:string", "tơ"), new Giong("goat", "Dê", Items.WHEAT, "lúa mì", "minecraft:goat_horn", "sừng"));

	@Override
	public void mo(KhungCoChe k) {
		k.trang("minecraft:shears", (p, m) -> ve(k, p, m), (p, nut) -> {
			if (!p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) return;
			if (nut.equals("cham") && k.hoi(p, "cham", 40)) cham(k, p);
			k.moTrang(p);
		});
	}

	private static List<Animal> quanh(KhungCoChe k, ServerPlayer p) {
		return p.level().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(Math.clamp(k.nguyen("ban_kinh", 8), 2, 16)), a -> a.isAlive() && giong(a) != null);
	}

	private static Giong giong(Animal a) {
		String id = BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).getPath();
		return GIONG.stream().filter(g -> g.loai.equals(id)).findFirst().orElse(null);
	}

	private void ve(KhungCoChe k, ServerPlayer p, Man m) {
		m.them(Khoi.the("Đứng trong chuồng rồi chăm: mỗi con ăn một phần thức ăn trong túi. Đủ " + k.nguyen("du", 3) + " lần chăm thì cho sản vật và Tro Canh, không phải giết. Hai lần chăm cùng một con cách nhau "
			+ k.nguyen("nghi_phut", 5) + " phút.").mon("minecraft:shears").mau("aqua"));
		m.them(Khoi.dong("Thú phải lớn, đủ máu, có hàng rào quanh mình, mỗi loài không quá " + k.nguyen("chat", 12) + " con. Mỗi giờ chơi nhận tối đa " + k.nguyen("san_gio", 12) + " sản vật."));
		List<Animal> ds = quanh(k, p);
		for (Giong g : GIONG) {
			long so = ds.stream().filter(a -> giong(a) == g).count();
			m.them(Khoi.muc(g.ten + " cho " + g.tenSanVat + ", ăn " + g.tenAn + (so > 0 ? ": " + so + " con quanh đây" : ": chưa có con nào")).mon(BuiltInRegistries.ITEM.getKey(g.an).toString()));
		}
		m.nut("cham", "Chăm cả chuồng");
	}

	private void cham(KhungCoChe k, ServerPlayer p) {
		List<Animal> ds = quanh(k, p);
		long nay = p.level().getServer().overworld().getGameTime(), nghi = k.nguyen("nghi_phut", 5) * 1200L;
		int du = k.nguyen("du", 3), duoc = 0, sanVat = 0;
		String vi = ds.isEmpty() ? "Quanh đây chưa có cừu, gà, mèo nhà hay dê." : "";
		for (Animal a : ds) {
			Giong g = giong(a);
			String vuong = LuatChuong.vuong(!(a instanceof TamableAnimal t) || t.isOwnedBy(p), !a.isBaby(), a.getHealth() >= a.getMaxHealth(), coRao(a), ds.stream().filter(x -> giong(x) == g).count() > k.nguyen("chat", 12),
				LuatChuong.conNghi(LuatChuong.docThe(a.entityTags(), "dq2.chanluc."), nay, nghi));
			int diem = (int) LuatChuong.docThe(a.entityTags(), "dq2.cham.") + 1, o = oMon(p, g.an);
			if (vuong.isEmpty() && o < 0) vuong = "Trong túi thiếu " + g.tenAn + ".";
			if (vuong.isEmpty() && diem >= du && k.tranGio(p, "san", 1, k.nguyen("san_gio", 12)) == 0) vuong = "Đã nhận đủ sản vật cho giờ chơi này.";
			if (!vuong.isEmpty()) {
				if (vi.isEmpty()) vi = g.ten + ": " + vuong;
				continue;
			}
			p.getInventory().removeItem(o, 1);
			duoc++;
			if (diem >= du) {
				sanVat++;
				k.qua(p, a instanceof Sheep c ? "minecraft:" + c.getColor().getSerializedName() + "_wool" : g.sanVat, 1);
			}
			datThe(a, "dq2.cham.", diem >= du ? 0 : diem);
			datThe(a, "dq2.chanluc.", nay);
		}
		if (sanVat > 0) k.qua(p, "nl:tro_canh", sanVat * k.nguyen("tro", 2));
		Chu.chat(p, duoc > 0 ? "Đã chăm " + duoc + " con, " + sanVat + " con cho sản vật." + (vi.isEmpty() ? "" : " Còn lại: " + vi) : vi, duoc > 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
	}

	private static int oMon(ServerPlayer p, Item mon) {
		for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).is(mon)) return i;
		return -1;
	}

	private static boolean coRao(Animal a) {
		BlockPos o = a.blockPosition();
		for (BlockPos q : BlockPos.betweenClosed(o.offset(-5, -1, -5), o.offset(5, 1, 5))) {
			BlockState t = a.level().getBlockState(q);
			if (t.is(BlockTags.FENCES) || t.is(BlockTags.FENCE_GATES) || t.is(BlockTags.WALLS)) return true;
		}
		return false;
	}

	private static void datThe(Animal a, String dau, long gia) {
		for (String t : List.copyOf(a.entityTags())) if (t.startsWith(dau)) a.removeTag(t);
		a.addTag(dau + gia);
	}
}

/** Phần tính của chuồng nuôi, không đụng game. */
final class LuatChuong {
	/** Câu nói vì sao con này chưa chăm được, rỗng khi chăm được. */
	static String vuong(boolean cuaMinh, boolean lon, boolean khoe, boolean coRao, boolean chat, long conNghi) {
		if (!cuaMinh) return "Con này chưa phải thú nhà của bạn.";
		if (!lon) return "Còn non, chờ lớn đã.";
		if (!khoe) return "Đang bị thương, cho nó hồi máu trước.";
		if (!coRao) return "Chưa có hàng rào quanh chỗ nó đứng.";
		if (chat) return "Chuồng quá chật, tách bớt ra.";
		return conNghi > 0 ? "Vừa chăm rồi, chờ thêm " + ((conNghi + 1199) / 1200) + " phút." : "";
	}

	/** Số tick còn phải chờ; lanCuoi 0 là chưa chăm lần nào. */
	static long conNghi(long lanCuoi, long nay, long nghi) {
		return lanCuoi == 0 ? 0 : Math.max(0, lanCuoi + nghi - nay);
	}

	/** Số đứng sau dấu trong các thẻ của con vật; không có hay hỏng thì 0. */
	static long docThe(Set<String> the, String dau) {
		for (String t : the) if (t.startsWith(dau) && t.substring(dau.length()).matches("\\d{1,18}")) return Long.parseLong(t.substring(dau.length()));
		return 0;
	}
}
