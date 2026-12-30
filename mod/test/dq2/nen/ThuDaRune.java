package dqboss.mixin;

import chung.Kiem;
import dqboss.DqBoss;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import org.spongepowered.asm.mixin.injection.Inject;

/** Danh sách thẻ mà Runeforged không quay đá rune, và cách nhận ra con của lồng mang bảng đồ rỗng. Nằm trong gói của mixin để bài thử biên dịch lại đúng lớp ấy từ mã nguồn; điểm chèn thì ThuMixinDungChung soát. */
public class ThuDaRune {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		daRune();
		thuTuChet();
		Kiem.xong();
	}

	/** Xác sống không cần thế giới: chỉ bỏ bước quay bảng đồ, còn lại là mã thật của game. */
	private static final class XacSong extends Zombie {
		private XacSong(EntityType<? extends Zombie> loai, Level w) {
			super(loai, w);
		}

		@Override
		public void dropFromLootTable(ServerLevel w, DamageSource nguon, boolean nguoiGiet, ResourceKey<LootTable> bang) {}
	}

	private static void dat(Class<?> lop, String ten, Object o, Object gia) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		f.set(o, gia);
	}

	private static XacSong con(String bang, String... the) throws Exception {
		Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
		f.setAccessible(true);
		XacSong e = (XacSong) ((sun.misc.Unsafe) f.get(null)).allocateInstance(XacSong.class);
		dat(Entity.class, "type", e, EntityTypes.ZOMBIE);
		dat(Entity.class, "tags", e, Set.of(the));
		dat(Entity.class, "uuid", e, UUID.randomUUID());
		dat(Mob.class, "lootTable", e, Optional.ofNullable(bang).map(x -> ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(x))));
		return e;
	}

	/** Đi đúng thứ tự của hurtServer rồi die: hỏi ALLOW_DEATH, rơi đồ (Mob xoá bảng riêng ở đây), sau đó Runeforged mới hỏi luật rơi đồ. */
	private static boolean conQuay(XacSong e) throws Exception {
		ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(e, null, 1);
		Method roi = Mob.class.getDeclaredMethod("dropFromLootTable", ServerLevel.class, DamageSource.class, boolean.class);
		roi.setAccessible(true);
		roi.invoke(e, null, null, false);
		for (Method h : RuneforgedDaMixin.class.getDeclaredMethods()) if (h.getName().equals("dqboss$khongRoi")) {
			h.setAccessible(true);
			return (boolean) h.invoke(null, Boolean.TRUE, e);
		}
		throw new IllegalStateException("mixin khong con ham dqboss$khongRoi");
	}

	private static void thuTuChet() throws Exception {
		for (Method h : RuneforgedDaMixin.class.getDeclaredMethods()) {
			Inject x = h.getAnnotation(Inject.class);
			if (x == null || !List.of(x.method()).contains("register")) continue;
			h.setAccessible(true);
			h.invoke(null, (Object) null); // Runeforged gọi register lúc mở game
		}
		XacSong mau = con("minecraft:empty", "quantri.spawner");
		Kiem.dung("luc con song: getLootTable la bang rong", mau.getLootTable().orElseThrow().identifier().toString().equals("minecraft:empty"), mau.getLootTable());
		boolean quay = conQuay(mau);
		Kiem.dung("roi do xong: game da xoa bang rieng, getLootTable la bang cua loai", mau.getLootTable().equals(EntityTypes.ZOMBIE.getDefaultLootTable()), mau.getLootTable());
		Kiem.dung("con cua long mang bang rong chet theo dung thu tu cua game: khong quay da rune", !quay, quay);
		Kiem.dung("con cua long khong mang bang rieng: van quay", conQuay(con(null, "quantri.spawner")), "");
		Kiem.dung("con cua long mang bang rieng trung bang cua loai: van quay", conQuay(con("minecraft:entities/zombie", "quantri.spawner")), "");
		Kiem.dung("quai khong the mang bang rong: van quay", conQuay(con("minecraft:empty")), "");
		Kiem.dung("quai tran 2.0: khong quay", !conQuay(con(null, "dq2raid")), "");
		XacSong hut = con("minecraft:empty", "quantri.spawner");
		ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(hut, null, 1); // noi khac huy cai chet, roi con nay duoc tra bang thuong
		dat(Mob.class, "lootTable", hut, Optional.empty());
		Kiem.dung("thoat chet mot lan roi doi sang bang thuong: van quay", conQuay(hut), "");

		Method h = RuneforgedDaMixin.class.getDeclaredMethod("dqboss$khongLuotQuay", LootTable.class);
		h.setAccessible(true);
		Kiem.dung("ten bang khong ton tai (LootTable.EMPTY): rong", (boolean) h.invoke(null, LootTable.EMPTY), "");
		Kiem.dung("bang trong du lieu de trong: rong", (boolean) h.invoke(null, LootTable.lootTable().build()), "");
		Kiem.dung("bang co luot quay: khong rong", !(boolean) h.invoke(null, LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.BONE))).build()), "");
	}

	private static void daRune() throws Exception {
		Method h = RuneforgedDaMixin.class.getDeclaredMethod("dqboss$khongRoiGi", Collection.class, boolean.class);
		h.setAccessible(true);
		for (String t : List.of(DqBoss.KHONG_ROI, DqBoss.LINH, "dq2raid", "dq2.goibay", "dq2.con"))
			Kiem.dung("the " + t + ": khong quay da rune", (boolean) h.invoke(null, List.of("la", t), false), "");
		Kiem.dung("con cua long mang bang do rong: khong quay", (boolean) h.invoke(null, List.of("quantri.spawner"), true), "");
		for (String t : List.of("quantri.spawner", DqBoss.THE, "dqboss.moc_tinh", "dqraid", "dqraid.boss", "dqmay.1", "dqquai.hang.tinhnhue", "dq2.quai.x", "dq2raid.keo.loi"))
			Kiem.dung("the " + t + ": van quay nhu cu", !(boolean) h.invoke(null, List.of(t), false), "");
		Kiem.dung("quai tu nhien khong the: van quay, ke ca khi mod khac cho bang do rong", !(boolean) h.invoke(null, List.of(), true), "");
		// ba chữ viết thẳng trong mixin phải khớp hằng ở nơi gắn thẻ
		for (String[] x : new String[][] {{"SoQuai", "THE_TRAN", "dq2raid"}, {"NetGoiBay", "THE_DUOC_GOI", "dq2.goibay"}, {"NetPhanThan", "CON", "dq2.con"}}) {
			var f = Class.forName("dq2quai." + x[0]).getDeclaredField(x[1]);
			f.setAccessible(true);
			Kiem.dung(x[0] + "." + x[1] + " khop chu trong mixin", x[2].equals(f.get(null)), f.get(null));
		}
	}
}
