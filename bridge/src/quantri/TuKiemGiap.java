package quantri;

import com.mojang.authlib.GameProfile;
import dqchung.CongTac;
import dqchung.LenhChoi;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.AABB;
import quantri.GiapHenXui.Dong;
import quantri.GiapHenXui.Loai;

/** Tự kiểm G12 (giáp một dòng tốt), chạy trong /quantri-tukiem. Tự bật công tắc g12 rồi trả lại. */
final class TuKiemGiap {
	private static final BlockPos CHO = new BlockPos(8, 250, 8);
	private final ServerLevel w;

	TuKiemGiap(ServerLevel w) {
		this.w = w;
	}

	void chay() throws Exception {
		boolean truoc = CongTac.bat("g12");
		try {
			CongTac.dat("g12", true);
			cheTao();
			crafter();
			manDoi();
			suaNhuom();
			banRen();
			de(false);
			de(true);
			tran();
			tat();
		} finally {
			CongTac.dat("g12", truoc);
			w.setBlock(CHO, Blocks.AIR.defaultBlockState(), 2);
			w.getEntitiesOfClass(ItemEntity.class, new AABB(CHO).inflate(6)).forEach(Entity::discard);
		}
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		TuKiem.kiem("g12 " + ten, ok, thay);
	}

	private static final class Nguoi extends FakePlayer {
		Nguoi(ServerLevel w) {
			super(w, new GameProfile(UUID.randomUUID(), "TuKiem"));
			setPos(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 2.5);
		}
	}

	private Nguoi nguoi(int xp) {
		Nguoi p = new Nguoi(w);
		p.experienceLevel = xp;
		return p;
	}

	private static void bam(AbstractContainerMenu m, int o, ContainerInput kieu, Nguoi p) {
		m.clicked(o, 0, kieu, p);
	}

	/** Đúng một dòng kiểu mới, đúng loại, trị số và cấp. */
	private static boolean moi(ItemStack s, Loai l, double luc, int cap, boolean daDoi) {
		return GiapHenXui.laKieuMoi(s) && GiapHenXui.daDoi(s) == daDoi && GiapHenXui.doc(s).equals(List.of(new Dong(l, true, luc, cap, false)));
	}

	private static String ta(ItemStack s) {
		return s.getItem() + " " + GiapHenXui.doc(s) + (GiapHenXui.laKieuMoi(s) ? " moi" : " cu") + (GiapHenXui.daDoi(s) ? " daDoi" : "");
	}

	private static ItemStack cu(Item i, Dong... d) {
		ItemStack s = new ItemStack(i);
		GiapHenXui.ghi(s, List.of(d));
		return s;
	}

	private static ItemStack mon(Item i, Loai l, int cap, boolean daDoi) {
		ItemStack s = new ItemStack(i);
		GiapHenXui.ghiMoi(s, l, cap, daDoi);
		return s;
	}

	private static List<String> lore(ItemStack s) {
		return s.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().stream().map(c -> c.getString()).toList();
	}

	private CraftingMenu banCheTao(Nguoi p) {
		w.setBlock(CHO, Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
		CraftingMenu m = new CraftingMenu(1, p.getInventory(), ContainerLevelAccess.create(w, CHO));
		p.containerMenu = m;
		return m;
	}

	private void cheTao() {
		Nguoi p = nguoi(0);
		CraftingMenu m = banCheTao(p);
		for (int o : new int[] {1, 3, 4, 5, 6, 7, 8, 9}) m.getSlot(o).set(new ItemStack(Items.IRON_INGOT, 6));
		kiem("xem truoc chua co dong", !GiapHenXui.coDong(m.getSlot(0).getItem()), m.getSlot(0).getItem());
		bam(m, 0, ContainerInput.PICKUP, p);
		ItemStack ao = m.getCarried();
		kiem("che ao sat: 1 dong Mau x0,8", moi(ao, Loai.MAU, 0.8, 0, false), ta(ao));
		kiem("lore 1 dong tot", lore(ao).equals(List.of("▲ Máu tối đa +1,6")), lore(ao));
		m.setCarried(ItemStack.EMPTY);
		bam(m, 0, ContainerInput.QUICK_MOVE, p);
		int n = 0;
		for (int i = 0; i < 36; i++) if (moi(p.getInventory().getItem(i), Loai.MAU, 0.8, 0, false)) n++;
		kiem("shift che 5 cai: deu 1 dong co san, khong mo cua so", n == 5 && p.containerMenu == m, n + " cai, menu " + p.containerMenu.getClass().getSimpleName());

		// cả bộ netherite không chế được trên bàn, nên thử bốn ô bằng đồ sắt, da, kim cương
		record Bo(Item i, Loai l, double he) {}
		for (Bo b : List.of(new Bo(Items.LEATHER_HELMET, Loai.DAO, 0.6), new Bo(Items.DIAMOND_LEGGINGS, Loai.DANH, 1.0), new Bo(Items.IRON_BOOTS, Loai.CHAY, 0.8),
			new Bo(Items.COPPER_CHESTPLATE, Loai.MAU, 0.7), new Bo(Items.NETHERITE_HELMET, Loai.DAO, 1.3))) {
			ItemStack s = new ItemStack(b.i());
			OKetQua.vuaCheTao(s, List.of(new ItemStack(Items.STICK)));
			kiem("dong co san " + b.i(), moi(s, b.l(), b.he(), 0, false), ta(s));
		}
	}

	private void crafter() {
		w.setBlock(CHO, Blocks.CRAFTER.defaultBlockState(), 3);
		var be = (CrafterBlockEntity) w.getBlockEntity(CHO);
		for (int o : new int[] {0, 2, 3, 5}) be.setItem(o, new ItemStack(Items.LEATHER));
		w.getBlockState(CHO).tick(w, CHO, w.getRandom());
		var ra = w.getEntitiesOfClass(ItemEntity.class, new AABB(CHO).inflate(4), e -> e.getItem().is(Items.LEATHER_BOOTS));
		kiem("crafter: 1 dong tot", ra.size() == 1 && moi(ra.getFirst().getItem(), Loai.CHAY, 0.6, 0, false), ra.size() + " mon " + (ra.isEmpty() ? "" : ta(ra.getFirst().getItem())));
		ra.forEach(Entity::discard);
	}

	/** Đi đúng đường của người chơi: mở màn bằng lệnh rồi chạy lệnh của chữ bấm được. */
	private static void bamMan(Nguoi p, String nut) {
		kiem("lenh dq giap mo man", LenhChoi.chay(p, "dq giap"), nut);
		LenhChoi.chay(p, "dq bam " + ManGiap.MA + " " + nut);
	}

	private void manDoi() {
		Nguoi p = nguoi(0);
		double mau = p.getMaxHealth();
		p.setItemSlot(EquipmentSlot.CHEST, mon(Items.IRON_CHESTPLATE, Loai.MAU, 2, false));
		String json = ManGiap.dung(p).json();
		kiem("man co 2 nut doi", json.contains("CHEST.CUNG") && json.contains("CHEST.LUA") && !json.contains("CHEST.MAU"), json);
		HieuUngGiap.capNhat(p);
		kiem("mac ao moi: them mau", p.getMaxHealth() > mau, p.getMaxHealth());
		bamMan(p, "CHEST.DEM");
		ItemStack ao = p.getItemBySlot(EquipmentSlot.CHEST);
		kiem("dong cua o khac bi tu choi", moi(ao, Loai.MAU, 0.8, 2, false), ta(ao));
		bamMan(p, "CHEST.CUNG");
		ao = p.getItemBySlot(EquipmentSlot.CHEST);
		kiem("doi sang Cung, giu cap, ton luot", moi(ao, Loai.CUNG, 0.8, 2, true) && p.getMaxHealth() == mau, ta(ao) + " mau " + p.getMaxHealth());
		boolean lan2 = ManGiap.doi(p, "CHEST.LUA");
		kiem("khong doi duoc lan hai", !lan2 && moi(p.getItemBySlot(EquipmentSlot.CHEST), Loai.CUNG, 0.8, 2, true), ta(p.getItemBySlot(EquipmentSlot.CHEST)));
		kiem("man het nut sau khi doi", !ManGiap.dung(p).json().contains("CHEST."), ManGiap.dung(p).json());

		p.setItemSlot(EquipmentSlot.MAINHAND, mon(Items.DIAMOND_BOOTS, Loai.CHAY, 0, false));
		bamMan(p, "MAINHAND.DAY");
		kiem("doi mon dang cam", moi(p.getMainHandItem(), Loai.DAY, 1.0, 0, true), ta(p.getMainHandItem()));
		p.getInventory().setItem(20, mon(Items.DIAMOND_HELMET, Loai.DAO, 0, false));
		kiem("mon trong tui khong co trong man", !ManGiap.dung(p).json().contains("HEAD."), ManGiap.dung(p).json());

		Dong cuMau = new Dong(Loai.MAY, false, 1, 0, false);
		p.setItemSlot(EquipmentSlot.HEAD, cu(Items.IRON_HELMET, cuMau));
		boolean duoc = ManGiap.doi(p, "HEAD.DEM");
		kiem("giap cu khong doi mien phi", !duoc && GiapHenXui.doc(p.getItemBySlot(EquipmentSlot.HEAD)).equals(List.of(cuMau)), ta(p.getItemBySlot(EquipmentSlot.HEAD)));
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		kiem("giap nhat khong dong: khong doi", !ManGiap.doi(p, "HEAD.DEM") && !GiapHenXui.coDong(p.getItemBySlot(EquipmentSlot.HEAD)), ta(p.getItemBySlot(EquipmentSlot.HEAD)));

		p.setItemSlot(EquipmentSlot.LEGS, mon(Items.IRON_LEGGINGS, Loai.DANH, 0, false));
		CongTac.dat("g12", false);
		duoc = ManGiap.doi(p, "LEGS.HOI");
		kiem("tat g12: nut vo hieu", !duoc && moi(p.getItemBySlot(EquipmentSlot.LEGS), Loai.DANH, 0.8, 0, false), ta(p.getItemBySlot(EquipmentSlot.LEGS)));
		CongTac.dat("g12", true);
	}

	private ItemStack ghep(ItemStack a, ItemStack b) {
		Nguoi p = nguoi(0);
		CraftingMenu m = banCheTao(p);
		m.getSlot(1).set(a);
		m.getSlot(2).set(b);
		bam(m, 0, ContainerInput.PICKUP, p);
		return m.getCarried().copy();
	}

	private void suaNhuom() {
		ItemStack dung = mon(Items.IRON_CHESTPLATE, Loai.LUA, 0, true);
		dung.setDamageValue(100);
		ItemStack moiChe = mon(Items.IRON_CHESTPLATE, Loai.MAU, 0, false);
		moiChe.setDamageValue(100);
		for (boolean dao : new boolean[] {false, true}) {
			ItemStack ra = ghep(dao ? moiChe.copy() : dung.copy(), dao ? dung.copy() : moiChe.copy());
			kiem("ghep sua (mon da doi o " + (dao ? "sau" : "truoc") + "): khong hoi luot", moi(ra, Loai.LUA, 0.8, 0, true), ta(ra));
		}
		ItemStack tron = new ItemStack(Items.IRON_CHESTPLATE);
		tron.setDamageValue(100);
		ItemStack ra = ghep(tron, dung.copy());
		kiem("ghep sua voi do tron: giu dau", moi(ra, Loai.LUA, 0.8, 0, true), ta(ra));

		ItemStack giay = mon(Items.LEATHER_BOOTS, Loai.ROI, 1, true);
		ra = ghep(giay.copy(), new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("red_dye"))));
		kiem("nhuom: giu dong va dau", ra.is(Items.LEATHER_BOOTS) && ra.has(DataComponents.DYED_COLOR) && moi(ra, Loai.ROI, 0.6, 1, true), ta(ra));
	}

	private ItemStack ren(Item khuon, ItemStack goc, Item them) {
		w.setBlock(CHO, Blocks.SMITHING_TABLE.defaultBlockState(), 2);
		Nguoi p = nguoi(0);
		var m = new SmithingMenu(1, p.getInventory(), ContainerLevelAccess.create(w, CHO));
		p.containerMenu = m;
		m.getSlot(0).set(new ItemStack(khuon));
		m.getSlot(1).set(goc);
		m.getSlot(2).set(new ItemStack(them));
		bam(m, 3, ContainerInput.QUICK_MOVE, p);
		for (int i = 0; i < 36; i++) if (!p.getInventory().getItem(i).isEmpty()) return p.getInventory().getItem(i).copy();
		return ItemStack.EMPTY;
	}

	private void banRen() {
		Item len = Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE;
		ItemStack ra = ren(len, mon(Items.DIAMOND_CHESTPLATE, Loai.CUNG, 3, true), Items.NETHERITE_INGOT);
		kiem("len netherite: giu loai, cap, dau; tri so x1,3", ra.is(Items.NETHERITE_CHESTPLATE) && moi(ra, Loai.CUNG, 1.3, 3, true), ta(ra));
		ra = ren(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE, ra, Items.EMERALD);
		kiem("gan hoa van: khong doi gi", ra.has(DataComponents.TRIM) && moi(ra, Loai.CUNG, 1.3, 3, true), ta(ra));
		ItemStack goc = cu(Items.DIAMOND_CHESTPLATE, new Dong(Loai.CHAY, false, 1.1, 0, false), new Dong(Loai.MAU, true, 0.9, 2, true), new Dong(Loai.DAO, true, 1.2, 0, false));
		List<Dong> dong = GiapHenXui.doc(goc);
		List<String> chu = lore(goc);
		ra = ren(len, goc, Items.NETHERITE_INGOT);
		kiem("giap cu len netherite: khong doi dong nao", ra.is(Items.NETHERITE_CHESTPLATE) && GiapHenXui.doc(ra).equals(dong) && lore(ra).equals(chu) && !GiapHenXui.laKieuMoi(ra), ta(ra));
		ra = ren(len, new ItemStack(Items.DIAMOND_CHESTPLATE), Items.NETHERITE_INGOT);
		kiem("giap nhat len netherite: van khong co dong", ra.is(Items.NETHERITE_CHESTPLATE) && !GiapHenXui.coDong(ra), ta(ra));
		ItemStack an = cu(Items.IRON_CHESTPLATE, new Dong(Loai.MAU, true, 1, 0, false), Dong.AN);
		GiapHenXui.quayDongAn(an);
		kiem("dong ??? con sot: bo, khong quay", GiapHenXui.doc(an).equals(List.of(new Dong(Loai.MAU, true, 1, 0, false))), ta(an));
	}

	private ItemStack sach(String ten, int n) {
		var key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("giap", "sach/" + ten));
		var ra = w.getServer().reloadableRegistries().getLootTable(key).getRandomItems(new LootParams.Builder(w).create(LootContextParamSets.EMPTY));
		return ra.getFirst().copyWithCount(n);
	}

	private AnvilMenu datDe(boolean easy, Nguoi p, ItemStack mon, ItemStack sach) {
		Block khoi = easy ? BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("easyanvils", "minecraft/anvil")).orElseThrow() : Blocks.ANVIL;
		w.setBlock(CHO, khoi.defaultBlockState(), 2); // đặt lại mỗi lần để đe không sứt dần
		AnvilMenu m = easy ? (AnvilMenu) w.getBlockState(CHO).getMenuProvider(w, CHO).createMenu(1, p.getInventory(), p) : new AnvilMenu(1, p.getInventory(), ContainerLevelAccess.create(w, CHO));
		p.containerMenu = m;
		m.getSlot(0).set(mon);
		m.getSlot(1).set(sach);
		return m;
	}

	private void de(boolean easy) {
		String de = easy ? " (Easy Anvils)" : " (de thuong)";
		w.setBlock(CHO, Blocks.AIR.defaultBlockState(), 2);
		ItemStack goc = cu(Items.DIAMOND_CHESTPLATE, new Dong(Loai.CHAY, false, 1, 0, false), new Dong(Loai.MAU, true, 1, 2, true), new Dong(Loai.DAO, true, 1, 4, false));
		for (String ten : List.of("doi_menh", "thanh_tay", "khoa")) {
			Nguoi p = nguoi(30);
			AnvilMenu m = datDe(easy, p, goc.copy(), sach(ten, 2));
			ItemStack xem = m.getSlot(2).getItem();
			kiem(ten + ": xem truoc 1 dong, cap cao nhat, co canh bao" + de, moi(xem, Loai.MAU, 1.0, 4, false) && lore(xem).contains("Lấy ra là mất 3 dòng cũ."), lore(xem));
			for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
			bam(m, 2, ContainerInput.QUICK_MOVE, p);
			kiem(ten + ": day tui thi canh bao con nguyen, khong mat gi" + de,
				lore(m.getSlot(2).getItem()).contains("Lấy ra là mất 3 dòng cũ.") && m.getSlot(1).getItem().getCount() == 2 && p.experienceLevel == 30 && GiapHenXui.doc(m.getSlot(0).getItem()).size() == 3,
				lore(m.getSlot(2).getItem()) + " xp " + p.experienceLevel);
			w.getEntitiesOfClass(ItemEntity.class, new AABB(CHO).inflate(6)).forEach(Entity::discard);
			bam(m, 2, ContainerInput.PICKUP, p);
			ItemStack ra = m.getCarried();
			// đe sứt (12 % mỗi lần dùng) thì Easy Anvils thả sách thừa xuống đất, nên đếm cả hai chỗ
			int sachCon = m.getSlot(1).getItem().getCount() + w.getEntitiesOfClass(ItemEntity.class, new AABB(CHO).inflate(6), e -> Sach.cua(e.getItem()) != null).stream().mapToInt(e -> e.getItem().getCount()).sum();
			kiem(ten + ": lay ra het canh bao, ton 1 cuon 5 cap" + de,
				moi(ra, Loai.MAU, 1.0, 4, false) && lore(ra).equals(List.of("▲ Máu tối đa +3,6 (+4)")) && sachCon == 1 && p.experienceLevel == 25, ta(ra) + " " + lore(ra) + " xp " + p.experienceLevel + " sach " + sachCon);
		}
		Nguoi p = nguoi(30);
		AnvilMenu m = datDe(easy, p, mon(Items.DIAMOND_CHESTPLATE, Loai.MAU, 0, false), sach("doi_menh", 1));
		kiem("Doi Menh len mon con luot: khong ra" + de, !m.getSlot(2).hasItem(), m.getSlot(2).getItem());
		m = datDe(easy, p, mon(Items.DIAMOND_CHESTPLATE, Loai.LUA, 1, true), sach("doi_menh", 1));
		bam(m, 2, ContainerInput.PICKUP, p);
		kiem("Doi Menh len mon da doi: duoc chon lai, giu cap" + de, moi(m.getCarried(), Loai.MAU, 1.0, 1, false), ta(m.getCarried()));
		m.setCarried(ItemStack.EMPTY);
		m = datDe(easy, p, new ItemStack(Items.DIAMOND_CHESTPLATE), sach("doi_menh", 1));
		kiem("Doi Menh len giap khong dong: khong ra" + de, !m.getSlot(2).hasItem(), m.getSlot(2).getItem());
		m = datDe(easy, p, mon(Items.DIAMOND_CHESTPLATE, Loai.CUNG, 0, true), sach("cuong_hoa", 1));
		bam(m, 2, ContainerInput.PICKUP, p);
		kiem("Cuong Hoa mon moi: +1, giu dau" + de, moi(m.getCarried(), Loai.CUNG, 1.0, 1, true), ta(m.getCarried()));
		m.setCarried(ItemStack.EMPTY);
		w.setBlock(CHO, Blocks.AIR.defaultBlockState(), 2);
	}

	/** Bốn món mạnh nhất, cũ lẫn mới, vẫn không vượt trần cả bộ. */
	private void tran() {
		Nguoi p = nguoi(0);
		double mau = p.getMaxHealth();
		Dong manh = new Dong(Loai.MAU, true, 1.6, 5, false);
		p.setItemSlot(EquipmentSlot.HEAD, cu(Items.NETHERITE_HELMET, manh));
		p.setItemSlot(EquipmentSlot.CHEST, mon(Items.NETHERITE_CHESTPLATE, Loai.MAU, 5, false));
		p.setItemSlot(EquipmentSlot.LEGS, cu(Items.NETHERITE_LEGGINGS, manh));
		p.setItemSlot(EquipmentSlot.FEET, cu(Items.NETHERITE_BOOTS, manh));
		HieuUngGiap.capNhat(p);
		kiem("tong ca bo khong vuot tran +10 mau", Math.abs(p.getMaxHealth() - mau - 10) < 0.01, p.getMaxHealth() - mau);
		var chay = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
		p.setItemSlot(EquipmentSlot.FEET, mon(Items.NETHERITE_BOOTS, Loai.CHAY, 0, false));
		HieuUngGiap.capNhat(p);
		kiem("giay moi netherite: chay +6,5%", Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED) / chay - 1.065) < 0.001, p.getAttributeValue(Attributes.MOVEMENT_SPEED) / chay);
	}

	/** Tắt công tắc: quay như cũ, món kiểu mới không mất dòng đã chọn. */
	private void tat() {
		CongTac.dat("g12", false);
		ItemStack s = new ItemStack(Items.IRON_CHESTPLATE);
		OKetQua.vuaCheTao(s, List.of(new ItemStack(Items.IRON_INGOT)));
		kiem("tat: che ra 3 dong quay", GiapHenXui.doc(s).size() == 3 && !GiapHenXui.laKieuMoi(s), ta(s));
		ItemStack ra = ren(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, mon(Items.DIAMOND_CHESTPLATE, Loai.LUA, 2, true), Items.NETHERITE_INGOT);
		kiem("tat: mon kieu moi len netherite van giu dong", moi(ra, Loai.LUA, 1.3, 2, true), ta(ra));
		ra = ren(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, cu(Items.DIAMOND_CHESTPLATE, new Dong(Loai.MAU, true, 1, 0, false)), Items.NETHERITE_INGOT);
		kiem("tat: giap cu len netherite quay lai 3 dong", GiapHenXui.doc(ra).size() == 3 && !GiapHenXui.coDongAn(ra), ta(ra));
		ItemStack dau = mon(Items.IRON_CHESTPLATE, Loai.CUNG, 0, true);
		var tag = dau.get(DataComponents.CUSTOM_DATA);
		CongTac.dat("g12", true);
		kiem("bat lai: du lieu con nguyen", tag != null && tag.equals(dau.get(DataComponents.CUSTOM_DATA)) && !CustomData.EMPTY.equals(tag) && moi(dau, Loai.CUNG, 0.8, 0, true), ta(dau));
	}
}
