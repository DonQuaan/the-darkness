package quantri;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import dqchung.CongTac;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.AABB;
import quantri.GiapHenXui.Bac;
import quantri.GiapHenXui.Dong;
import quantri.GiapHenXui.Loai;

/** Bộ tự kiểm luật chơi, chạy trong server thử (tools/thu.sh) bằng lệnh console /quantri-tukiem; kết quả ở log, dòng [TuKiem]. Server thật không có lệnh này. */
final class TuKiem {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final BlockPos CHO = new BlockPos(8, 250, 8);
	private static boolean dangCho;
	private static int choGio;
	private static long gioCu;
	private static int dat;
	private static int hong;

	private final ServerLevel w;

	private TuKiem(ServerLevel w) {
		this.w = w;
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		d.register(Commands.literal("quantri-tukiem")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS))
			.executes(c -> {
				if (c.getSource().getEntity() != null) return 0; // chỉ console và rcon
				c.getSource().getServer().overworld().setChunkForced(CHO.getX() >> 4, CHO.getZ() >> 4, true);
				// đêm trăng máu (ngày 0, 13, 26...) ssbm cấm mọi creeper phá khối, đối chứng nổ ngoài vùng vô nghĩa: sang trưa hôm sau, xong thì trả đồng hồ
				gioCu = c.getSource().getServer().overworld().getOverworldClockTime();
				datGio(c.getSource().getServer(), (gioCu / 24000 + 1) * 24000 + 6000);
				choGio = 20;
				dangCho = true;
				c.getSource().sendSuccess(() -> Component.literal("da hen gio, xem log [TuKiem]"), false);
					return 1;
				})
				// riêng bản đồ: nặng (sinh thêm chunk) nên tách khỏi bộ chính
				.then(Commands.literal("bando").executes(c -> {
					if (c.getSource().getEntity() != null) return 0;
					dat = 0;
					hong = 0;
					TuKiemMoi.banDoNen(c.getSource().getServer());
					Bridge.LOG.info("[TuKiem] XONG: {} dat, {} HONG", dat, hong);
					return 1;
				})));
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (!dangCho || --choGio > 0 || !s.overworld().isPositionEntityTicking(CHO)) return;
			dangCho = false;
			new TuKiem(s.overworld()).chay();
			datGio(s, gioCu);
		});
	}

	private static void datGio(net.minecraft.server.MinecraftServer s, long gio) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "time set " + gio);
	}

	// ---------- Khung ----------
	interface Bai {
		void chay() throws Exception;
	}

	private void chay() {
		dat = 0;
		hong = 0;
		boolean g12 = CongTac.bat("g12");
		CongTac.dat("g12", false); // các bài giáp bên dưới thử cách quay cũ, cũng là phép thử "tắt g12"
		bai("ty le quay", this::tyLe);
		bai("che tao", this::cheTao);
		bai("may crafter", this::crafter);
		bai("ban ren", this::banRen);
		bai("sach (datapack)", this::sachDatapack);
		bai("de Easy Anvils", () -> de(true));
		bai("de Minecraft", () -> de(false));
		bai("de dung chung", this::deChung);
		bai("hieu luc giap", this::hieuLuc);
		bai("do kho", this::doKho);
		bai("spawner", this::spawner);
		bai("mau quai thuong", this::mauQuai);
		bai("file can bang", this::canBang);
		bai("dan lang", this::danLang);
		bai("tim boss", this::timBoss);
		bai("vung bao ve", this::vungBaoVe);
		bai("diem hoi sinh", this::hoiSinh);
		TuKiemMoi moi = new TuKiemMoi(w);
		bai("lenh nguoi choi", moi::lenhNguoiChoi);
		bai("kho do", moi::khoDo);
		bai("xp boss", moi::xpBoss);
		bai("quai pha can cu", moi::quaiPha);
		bai("ban do, dot kich", moi::khac);
		bai("giap mot dong", new TuKiemGiap(w)::chay);
		bai("cuong hoa +10", this::cuongHoaMuoi);
		bai("chuan do", this::chuanDo);
		CongTac.dat("g12", g12);
		w.getEntities((Entity) null, new AABB(CHO).inflate(30), e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard);
		w.setBlock(CHO, Blocks.AIR.defaultBlockState(), 2);
		w.setChunkForced(CHO.getX() >> 4, CHO.getZ() >> 4, false);
		Bridge.LOG.info("[TuKiem] XONG: {} dat, {} HONG", dat, hong);
	}

	private void bai(String ten, Bai b) {
		Bridge.LOG.info("[TuKiem] == {}", ten);
		try {
			b.chay();
		} catch (Throwable e) {
			hong++;
			Bridge.LOG.error("[TuKiem] HONG {}: nem loi", ten, e);
		}
	}

	static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		Bridge.LOG.info("[TuKiem] {} {}: {}", ok ? "DAT " : "HONG", ten, thay);
	}

	private static boolean gan(double a, double b, double sai) {
		return Math.abs(a - b) <= sai;
	}

	/** FakePlayer nhưng nhận sát thương. */
	private static final class Nguoi extends FakePlayer {
		Nguoi(ServerLevel w) {
			super(w, new GameProfile(UUID.randomUUID(), "TuKiem"));
			setPos(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 2.5);
			attackStrengthTicker = 1000; // đòn đánh đã hồi đủ
			getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(8);
		}

		@Override
		public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
			return false;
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

	private static int dem(Nguoi p, java.util.function.Predicate<ItemStack> t) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (t.test(p.getInventory().getItem(i))) n += p.getInventory().getItem(i).getCount();
		return n;
	}

	private static void doDay(Nguoi p) {
		for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
	}

	private static ItemStack giap(Item i, Dong... d) {
		ItemStack s = new ItemStack(i);
		GiapHenXui.ghi(s, List.of(d));
		return s;
	}

	private static Dong dong(Loai l, boolean tot, double luc) {
		return new Dong(l, tot, luc, 0, false);
	}

	private ItemStack sach(String ten, int n) {
		var key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("giap", "sach/" + ten));
		var ra = w.getServer().reloadableRegistries().getLootTable(key).getRandomItems(new LootParams.Builder(w).create(LootContextParamSets.EMPTY));
		return ra.isEmpty() ? ItemStack.EMPTY : ra.getFirst().copyWithCount(n);
	}

	// ---------- 1. Giáp ----------
	private void tyLe() {
		Map<Bac, Item> mon = new EnumMap<>(Map.of(Bac.DA, Items.LEATHER_BOOTS, Bac.XICH, Items.CHAINMAIL_HELMET, Bac.SAT, Items.IRON_CHESTPLATE, Bac.KIM_CUONG, Items.DIAMOND_LEGGINGS, Bac.NETHERITE, Items.NETHERITE_HELMET));
		mon.forEach((b, i) -> {
			int n = 5000;
			int tot = 0;
			int caTot = 0;
			int caXau = 0;
			boolean trung = false;
			for (int k = 0; k < n; k++) {
				ItemStack s = new ItemStack(i);
				GiapHenXui.quay(s);
				var ds = GiapHenXui.doc(s);
				int t = (int) ds.stream().filter(Dong::tot).count();
				tot += t;
				if (t == 3) caTot++;
				if (t == 0) caXau++;
				trung |= ds.stream().map(Dong::loai).distinct().count() != 3;
			}
			double p = tot / (3.0 * n);
			kiem("ty le " + b, Bac.cua(new ItemStack(i)) == b && gan(p, b.tyLe, 0.02) && !trung,
				String.format(Locale.ROOT, "tot %.1f%% (dat %.0f%%), ca 3 tot %.1f%%, ca 3 xau %.1f%%, %d mon", p * 100, b.tyLe * 100, caTot * 100.0 / n, caXau * 100.0 / n, n));
		});
		for (Item i : List.of(Items.COPPER_CHESTPLATE, Items.GOLDEN_BOOTS, Items.TURTLE_HELMET)) kiem("bac " + i, Bac.cua(new ItemStack(i)) == Bac.XICH, Bac.cua(new ItemStack(i)));
		for (Item i : List.of(Items.ELYTRA, Items.PLAYER_HEAD, Items.CARVED_PUMPKIN, Items.DIAMOND_HORSE_ARMOR, Items.IRON_SWORD)) kiem("khong phai giap " + i, !GiapHenXui.laGiap(new ItemStack(i)), "");
		Map<Bac, List<String>> mod = new EnumMap<>(Bac.class);
		for (Item i : BuiltInRegistries.ITEM) {
			var id = BuiltInRegistries.ITEM.getKey(i);
			if (!id.getNamespace().equals("minecraft") && GiapHenXui.laGiap(new ItemStack(i))) mod.computeIfAbsent(Bac.cua(new ItemStack(i)), k -> new ArrayList<>()).add(id.toString());
		}
		mod.forEach((b, l) -> Bridge.LOG.info("[TuKiem] giap mod bac {}: {}", b, l));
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
		kiem("ban che tao: xem truoc chua co dong", m.getSlot(0).getItem().is(Items.IRON_CHESTPLATE) && !GiapHenXui.coDong(m.getSlot(0).getItem()), m.getSlot(0).getItem());
		bam(m, 0, ContainerInput.PICKUP, p);
		kiem("nhat 1 cai: co 3 dong", GiapHenXui.doc(m.getCarried()).size() == 3 && !GiapHenXui.coDongAn(m.getCarried()), GiapHenXui.doc(m.getCarried()));
		m.setCarried(ItemStack.EMPTY);
		bam(m, 0, ContainerInput.QUICK_MOVE, p);
		var khac = new HashSet<String>();
		int duDong = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (!s.is(Items.IRON_CHESTPLATE)) continue;
			if (GiapHenXui.doc(s).size() == 3) duDong++;
			khac.add(GiapHenXui.doc(s).toString());
		}
		kiem("shift-click 5 cai: moi cai quay rieng", duDong == 5 && khac.size() == 5, duDong + " cai du dong, " + khac.size() + " bo khac nhau");

		doDay(p);
		for (int o : new int[] {1, 3, 4, 5, 6, 7, 8, 9}) m.getSlot(o).set(new ItemStack(Items.DIAMOND, 1));
		bam(m, 0, ContainerInput.QUICK_MOVE, p);
		kiem("day tui: khong lo ket qua, khong mat nguyen lieu", m.getSlot(0).getItem().is(Items.DIAMOND_CHESTPLATE) && !GiapHenXui.coDong(m.getSlot(0).getItem()) && m.getSlot(1).getItem().getCount() == 1, m.getSlot(0).getItem());

		p = nguoi(0);
		m = banCheTao(p);
		ItemStack a = giap(Items.IRON_BOOTS, dong(Loai.CHAY, false, 1));
		a.setDamageValue(100);
		ItemStack b = new ItemStack(Items.IRON_BOOTS);
		b.setDamageValue(100);
		var dongCu = GiapHenXui.doc(a);
		m.getSlot(1).set(a);
		m.getSlot(2).set(b);
		bam(m, 0, ContainerInput.PICKUP, p);
		kiem("ghep sua do: giu dong cu, khong quay", GiapHenXui.doc(m.getCarried()).equals(dongCu), GiapHenXui.doc(m.getCarried()));

		p = nguoi(0);
		m = banCheTao(p);
		m.getSlot(1).set(new ItemStack(Items.LEATHER_BOOTS));
		m.getSlot(2).set(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("red_dye"))));
		bam(m, 0, ContainerInput.PICKUP, p);
		kiem("nhuom giap khong dong: khong quay", m.getCarried().is(Items.LEATHER_BOOTS) && !GiapHenXui.coDong(m.getCarried()), m.getCarried());
	}

	private void crafter() {
		w.setBlock(CHO, Blocks.CRAFTER.defaultBlockState(), 3);
		var be = (CrafterBlockEntity) w.getBlockEntity(CHO);
		for (int o : new int[] {0, 2, 3, 5}) be.setItem(o, new ItemStack(Items.LEATHER));
		w.getBlockState(CHO).tick(w, CHO, w.getRandom());
		var ra = w.getEntitiesOfClass(ItemEntity.class, new AABB(CHO).inflate(4), e -> e.getItem().is(Items.LEATHER_BOOTS));
		kiem("crafter: giay da co 3 dong", ra.size() == 1 && GiapHenXui.doc(ra.getFirst().getItem()).size() == 3, ra.size() + " mon");
		ra.forEach(Entity::discard);
	}

	private void banRen() {
		w.setBlock(CHO, Blocks.SMITHING_TABLE.defaultBlockState(), 2);
		Nguoi p = nguoi(0);
		var m = new SmithingMenu(1, p.getInventory(), ContainerLevelAccess.create(w, CHO));
		p.containerMenu = m;
		Dong khoa = new Dong(Loai.MAU, true, 1, 2, true);
		m.getSlot(0).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 2));
		m.getSlot(1).set(giap(Items.DIAMOND_CHESTPLATE, dong(Loai.CHAY, false, 1), khoa, dong(Loai.DAO, true, 1)));
		m.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT, 2));
		var xem = GiapHenXui.doc(m.getSlot(3).getItem());
		kiem("ban ren: xem truoc chi thay dong khoa", m.getSlot(3).getItem().is(Items.NETHERITE_CHESTPLATE) && xem.equals(List.of(khoa, Dong.AN, Dong.AN)), xem);
		doDay(p);
		bam(m, 3, ContainerInput.QUICK_MOVE, p);
		kiem("ban ren day tui: van che", GiapHenXui.doc(m.getSlot(3).getItem()).equals(xem) && m.getSlot(1).hasItem(), GiapHenXui.doc(m.getSlot(3).getItem()));
		p.getInventory().clearContent();
		bam(m, 3, ContainerInput.QUICK_MOVE, p);
		ItemStack ra = p.getInventory().getItem(8);
		for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).is(Items.NETHERITE_CHESTPLATE)) ra = p.getInventory().getItem(i);
		var ds = GiapHenXui.doc(ra);
		kiem("ban ren: quay lai, giu dong khoa", ds.size() == 3 && ds.contains(khoa) && !ds.contains(Dong.AN) && !m.getSlot(1).hasItem() && m.getSlot(0).getItem().getCount() == 1, ds);
		m.getSlot(0).set(new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE));
		m.getSlot(1).set(ra.copy());
		m.getSlot(2).set(new ItemStack(Items.EMERALD));
		kiem("gan hoa van: khong quay lai", GiapHenXui.doc(m.getSlot(3).getItem()).equals(ds), m.getSlot(3).getItem());
	}

	// ---------- 2. Sách ----------
	private void sachDatapack() {
		for (Sach s : Sach.values()) {
			ItemStack i = sach(s.name().toLowerCase(Locale.ROOT), 1);
			kiem("loot giap:sach/" + s.name().toLowerCase(Locale.ROOT), Sach.cua(i) == s && i.getMaxStackSize() == 16 && i.hasFoil(), i.getHoverName().getString());
		}
		Map<Sach, Integer> n = new EnumMap<>(Sach.class);
		for (int i = 0; i < 4000; i++) n.merge(Sach.cua(sach("ngau_nhien", 1)), 1, Integer::sum);
		kiem("loot giap:sach/ngau_nhien 80/20, khong con Thanh Tay, Khoa", n.size() == 2 && gan(n.get(Sach.DOI_MENH), 3200, 130) && gan(n.get(Sach.CUONG_HOA), 800, 110), n);
	}

	private boolean deSapVo;

	private Block khoiDe(boolean easy) {
		if (!easy) return deSapVo ? Blocks.DAMAGED_ANVIL : Blocks.ANVIL;
		return BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("easyanvils", deSapVo ? "minecraft/damaged_anvil" : "minecraft/anvil")).orElseThrow();
	}

	private AnvilMenu moDe(boolean easy, Nguoi p) {
		var khoi = khoiDe(easy);
		if (!w.getBlockState(CHO).is(khoi)) w.setBlock(CHO, khoi.defaultBlockState(), 2);
		AnvilMenu m = easy ? (AnvilMenu) w.getBlockState(CHO).getMenuProvider(w, CHO).createMenu(1, p.getInventory(), p) : new AnvilMenu(1, p.getInventory(), ContainerLevelAccess.create(w, CHO));
		p.containerMenu = m;
		return m;
	}

	private AnvilMenu datDe(boolean easy, Nguoi p, ItemStack mon, ItemStack sach) {
		AnvilMenu m = moDe(easy, p);
		m.getSlot(0).set(mon);
		m.getSlot(1).set(sach);
		return m;
	}

	/**
	 * Đe sứt (12 % mỗi lần lấy) làm Easy Anvils thả sách xuống đất hoặc đóng ô, bài đếm sách hỏng ngẫu nhiên: các bài không thử đe sứt
	 * thì làm lại trên đe mới. Đe sứt có bài riêng ("de sut khong mat sach", "de vo").
	 */
	private boolean sut(boolean easy) {
		if (w.getBlockState(CHO).is(khoiDe(easy))) return false;
		w.getEntitiesOfClass(ItemEntity.class, new AABB(CHO).inflate(6)).forEach(Entity::discard);
		return true;
	}

	private void de(boolean easy) {
		w.setBlock(CHO, Blocks.AIR.defaultBlockState(), 2);
		// đe sứt (12 % mỗi lần dùng) không được làm mất sách còn lại
		int sut = 0;
		int mat = 0;
		for (int i = 0; i < 80; i++) {
			Nguoi x = nguoi(30);
			w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(CHO).inflate(4)).forEach(r -> r.discard());
			AnvilMenu n = datDe(easy, x, giap(Items.DIAMOND_CHESTPLATE, dong(Loai.MAY, false, 0.8), dong(Loai.MAU, true, 1)), sach("thanh_tay", 3));
			bam(n, 2, ContainerInput.PICKUP, x);
			if (w.getBlockState(CHO).is(khoiDe(easy))) continue;
			sut++;
			var roi = w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(CHO).inflate(4));
			int nam = roi.stream().mapToInt(r -> r.getItem().getCount()).sum();
			if (n.getSlot(1).getItem().getCount() + nam != 2) mat++;
		}
		kiem("de sut khong mat sach (" + (easy ? "Easy Anvils" : "thuong") + ")", mat == 0, mat + "/" + sut);
		w.setBlock(CHO, Blocks.AIR.defaultBlockState(), 2);
		Dong xauNhe = dong(Loai.MAY, false, 0.8);
		Dong xauNang = dong(Loai.CHAY, false, 1.2);
		Dong tot = dong(Loai.MAU, true, 1);
		Supplier<ItemStack> ao = () -> giap(Items.DIAMOND_CHESTPLATE, xauNhe, xauNang, tot);

		Nguoi p;
		AnvilMenu m;
		do {
			p = nguoi(30);
			m = datDe(easy, p, ao.get(), sach("thanh_tay", 3));
			bam(m, 2, ContainerInput.PICKUP, p);
		} while (sut(easy));
		Bridge.LOG.info("[TuKiem] menu {}", m.getClass().getName());
		kiem("Thanh Tay xoa dong xau nang nhat", GiapHenXui.doc(m.getCarried()).equals(List.of(xauNhe, tot)) && m.getSlot(1).getItem().getCount() == 2 && !m.getSlot(0).hasItem() && p.experienceLevel == 25,
			GiapHenXui.doc(m.getCarried()) + " con " + m.getSlot(1).getItem().getCount() + " sach, xp " + p.experienceLevel);

		do {
			p = nguoi(30);
			m = datDe(easy, p, ao.get(), sach("khoa", 1));
			bam(m, 2, ContainerInput.QUICK_MOVE, p);
		} while (sut(easy));
		int coKhoa = dem(p, s -> GiapHenXui.doc(s).stream().anyMatch(d -> d.khoa() && d.loai() == Loai.MAU));
		kiem("Khoa (shift-click)", coKhoa == 1 && !m.getSlot(0).hasItem() && !m.getSlot(1).hasItem() && !m.getSlot(2).hasItem() && p.experienceLevel == 22, coKhoa + " mon, xp " + p.experienceLevel);

		do {
			p = nguoi(60);
			m = datDe(easy, p, ao.get(), sach("cuong_hoa", 15));
			for (int cap = 1; cap <= 5; cap++) {
				if (cap > 1) m.getSlot(0).set(m.getCarried());
				m.setCarried(ItemStack.EMPTY);
				bam(m, 2, ContainerInput.PICKUP, p);
			}
		} while (sut(easy));
		var d5 = GiapHenXui.doc(m.getCarried()).get(2);
		kiem("Cuong Hoa +5 ton 1+2+3+4+5 cuon", d5.cap() == 5 && gan(d5.gia(), 4, 1e-6) && !m.getSlot(1).hasItem() && p.experienceLevel == 15, d5 + " xp " + p.experienceLevel);
		cuongHoaCao(easy);

		p = nguoi(30);
		m = datDe(easy, p, giap(Items.DIAMOND_CHESTPLATE, new Dong(Loai.MAU, true, 1, 2, false)), sach("cuong_hoa", 2));
		kiem("thieu sach thi khong ra", !m.getSlot(2).hasItem(), m.getSlot(2).getItem());

		do {
			p = nguoi(30);
			m = datDe(easy, p, new ItemStack(Items.IRON_SWORD), sach("cuong_hoa", 1));
			bam(m, 2, ContainerInput.PICKUP, p);
		} while (sut(easy));
		ItemStack kiemCao = m.getCarried().copy();
		ItemStack kiemThuong = new ItemStack(kiemCao.getItem());
		ItemStack kiemGhep = new net.minecraft.world.item.crafting.RepairItemRecipe().assemble(net.minecraft.world.item.crafting.CraftingInput.of(2, 1, List.of(kiemThuong, kiemCao)));
		kiem("ghep sua vu khi: giu cap Cuong Hoa", Sach.capVuKhi(kiemGhep) == 1, kiemGhep);
		kiem("Cuong Hoa vu khi", Sach.capVuKhi(m.getCarried()) == 1, m.getCarried().get(DataComponents.LORE).lines());

		// Đổi Mệnh: che, đầy túi vẫn che và không mất gì, lấy ra mới quay; bỏ vào lấy ra không quay lại
		p = nguoi(30);
		m = datDe(easy, p, ao.get(), sach("doi_menh", 2));
		var che = List.of(xauNhe, Dong.AN, tot);
		kiem("Doi Menh: xem truoc la ???", GiapHenXui.doc(m.getSlot(2).getItem()).equals(che), m.getSlot(2).getItem().get(DataComponents.LORE).lines().get(1).getString());
		doDay(p);
		bam(m, 2, ContainerInput.QUICK_MOVE, p);
		kiem("Doi Menh day tui: van che, khong mat sach/xp", GiapHenXui.doc(m.getSlot(2).getItem()).equals(che) && m.getSlot(1).getItem().getCount() == 2 && p.experienceLevel == 30, GiapHenXui.doc(m.getSlot(2).getItem()));
		bam(m, 2, ContainerInput.PICKUP, p);
		while (sut(easy)) {
			p = nguoi(30);
			m = datDe(easy, p, ao.get(), sach("doi_menh", 2));
			bam(m, 2, ContainerInput.PICKUP, p);
		}
		var moi = GiapHenXui.doc(m.getCarried());
		kiem("Doi Menh lay ra: quay that", moi.size() == 3 && !moi.contains(Dong.AN) && moi.contains(xauNhe) && moi.contains(tot) && m.getSlot(1).getItem().getCount() == 1 && !m.getSlot(2).hasItem(), moi);

		p = nguoi(3);
		m = datDe(easy, p, ao.get(), sach("doi_menh", 1));
		bam(m, 2, ContainerInput.PICKUP, p);
		kiem("thieu xp: khong lay duoc, van che", m.getCarried().isEmpty() && GiapHenXui.doc(m.getSlot(2).getItem()).equals(che), p.experienceLevel);

		do {
			p = nguoi(30);
			p.getInventory().setItem(0, ItemStack.EMPTY);
			m = datDe(easy, p, ao.get(), sach("doi_menh", 1));
			bam(m, 2, ContainerInput.SWAP, p);
		} while (sut(easy));
		kiem("phim so 1", GiapHenXui.doc(p.getInventory().getItem(0)).size() == 3 && !GiapHenXui.coDongAn(p.getInventory().getItem(0)) && !m.getSlot(0).hasItem(), GiapHenXui.doc(p.getInventory().getItem(0)));

		p = nguoi(30);
		m = datDe(easy, p, giap(Items.DIAMOND_CHESTPLATE, new Dong(Loai.MAU, true, 1, 0, true)), sach("doi_menh", 1));
		kiem("Doi Menh: tat ca da khoa thi khong ra", !m.getSlot(2).hasItem(), "");
		for (ItemStack sai : List.of(new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIRT), new ItemStack(Items.DIAMOND_PICKAXE), sach("khoa", 1), new ItemStack(Items.ELYTRA))) {
			for (String s : List.of("thanh_tay", "doi_menh", "khoa", "cuong_hoa")) {
				m = datDe(easy, p, sai.copy(), sach(s, 16));
				if (m.getSlot(2).hasItem()) kiem("dung sai mon " + sai + " + " + s, false, m.getSlot(2).getItem());
			}
		}
		m = datDe(easy, p, new ItemStack(Items.DIRT), sach("khoa", 5));
		m.setItemName("Dat xin");
		bam(m, 2, ContainerInput.PICKUP, p);
		kiem("dat ten kem sach sai mon: khong mat sach", m.getSlot(1).getItem().getCount() == 5, m.getCarried() + " / " + m.getSlot(1).getItem());
		m.setCarried(ItemStack.EMPTY);

		// Đồ thường vẫn chạy như cũ
		ItemStack kiem = new ItemStack(Items.IRON_SWORD);
		kiem.setDamageValue(200);
		m = datDe(easy, p, kiem, new ItemStack(Items.IRON_INGOT, 4));
		kiem("sua do thuong van duoc", m.getSlot(2).hasItem(), m.getSlot(2).getItem());

		// Đe vỡ khi đang dùng: phần sách thừa phải còn
		int lan = 0;
		deSapVo = true;
		while (lan < 1000) {
			lan++;
			p = nguoi(30);
			m = datDe(easy, p, ao.get(), sach("khoa", 3));
			bam(m, 2, ContainerInput.PICKUP, p);
			if (w.getBlockState(CHO).isAir()) break;
		}
		deSapVo = false;
		m.removed(p);
		int roi = dem(p, s -> Sach.cua(s) == Sach.KHOA);
		int giapCon = dem(p, GiapHenXui::laGiap);
		for (var e : w.getEntitiesOfClass(ItemEntity.class, new AABB(CHO).inflate(6))) {
			if (Sach.cua(e.getItem()) == Sach.KHOA) roi += e.getItem().getCount();
			if (GiapHenXui.laGiap(e.getItem())) giapCon += e.getItem().getCount();
			e.discard();
		}
		kiem("de vo o lan " + lan + ": con dung 2 sach, 1 giap", roi == 2 && giapCon == 1, roi + " sach, " + giapCon + " giap");
	}

	/** Cấp 6-10: mỗi cấp 5 cuốn, 3 × cấp kinh nghiệm; hết ở +10. */
	private void cuongHoaCao(boolean easy) {
		String de = easy ? " (Easy Anvils)" : " (de thuong)";
		for (int cu : new int[] {5, 9}) {
			Nguoi p;
			AnvilMenu m;
			do {
				p = nguoi(40);
				m = datDe(easy, p, giap(Items.DIAMOND_CHESTPLATE, new Dong(Loai.MAU, true, 1, cu, false)), sach("cuong_hoa", 16));
				bam(m, 2, ContainerInput.PICKUP, p);
			} while (sut(easy));
			var ds = GiapHenXui.doc(m.getCarried());
			kiem("giap +" + cu + " len +" + (cu + 1) + " ton 5 cuon " + 3 * (cu + 1) + " cap" + de, ds.size() == 1 && ds.getFirst().cap() == cu + 1 && m.getSlot(1).getItem().getCount() == 11 && p.experienceLevel == 40 - 3 * (cu + 1),
				ds + " con " + m.getSlot(1).getItem().getCount() + " sach, xp " + p.experienceLevel);
		}
		Nguoi p = nguoi(40);
		AnvilMenu m = datDe(easy, p, giap(Items.DIAMOND_CHESTPLATE, new Dong(Loai.MAU, true, 1, 10, false)), sach("cuong_hoa", 16));
		kiem("giap +10 khong dung them sach duoc" + de, !m.getSlot(2).hasItem(), m.getSlot(2).getItem());
		m = datDe(easy, p, giap(Items.DIAMOND_CHESTPLATE, new Dong(Loai.MAU, true, 1, 5, false)), sach("cuong_hoa", 4));
		kiem("co 4 cuon ma can 5 thi khong ra" + de, !m.getSlot(2).hasItem(), m.getSlot(2).getItem());
		do {
			p = nguoi(40);
			ItemStack kiemNam = new ItemStack(Items.IRON_SWORD);
			Sach.ghiCapVuKhi(kiemNam, 5);
			m = datDe(easy, p, kiemNam, sach("cuong_hoa", 16));
			bam(m, 2, ContainerInput.PICKUP, p);
		} while (sut(easy));
		kiem("vu khi +5 len +6 ton 5 cuon 18 cap" + de, Sach.capVuKhi(m.getCarried()) == 6 && m.getSlot(1).getItem().getCount() == 11 && p.experienceLevel == 22,
			"cap " + Sach.capVuKhi(m.getCarried()) + ", con " + m.getSlot(1).getItem().getCount() + " sach, xp " + p.experienceLevel);
	}

	/** Máu một golem mất khi ăn đòn 10 từ nguồn này (golem không giáp, 100 máu). */
	private float mauMat(java.util.function.Function<net.minecraft.world.damagesource.DamageSources, DamageSource> nguon) {
		var g = net.minecraft.world.entity.EntityTypes.IRON_GOLEM.create(w, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		g.setPos(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 0.5);
		float truoc = g.getHealth();
		g.hurtServer(w, nguon.apply(w.damageSources()), 10);
		return truoc - g.getHealth();
	}

	private void cuongHoaMuoi() {
		Dong goc = new Dong(Loai.MAU, true, 1, 0, false), muoi = new Dong(Loai.MAU, true, 1, 10, false);
		kiem("dong +10 gap 3 goc", gan(muoi.gia(), 3 * goc.gia(), 1e-9), goc.gia() + " -> " + muoi.gia());
		Nguoi p = nguoi(0);
		double mau = p.getMaxHealth();
		for (var o : new net.minecraft.world.entity.EquipmentSlot[] {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
			var mon = switch (o) {
				case HEAD -> Items.NETHERITE_HELMET;
				case CHEST -> Items.NETHERITE_CHESTPLATE;
				case LEGS -> Items.NETHERITE_LEGGINGS;
				default -> Items.NETHERITE_BOOTS;
			};
			p.setItemSlot(o, giap(mon, new Dong(Loai.MAU, true, 1.6, 10, false)));
		}
		HieuUngGiap.capNhat(p);
		kiem("bon mon +10 khong vuot tran ca bo", gan(p.getMaxHealth() - mau, Loai.MAU.tranTot, 0.01), p.getMaxHealth() - mau);

		// dòng mà trị số một mình đã chạm trần cả bộ thì không ép tiếp
		for (var c : List.of(java.util.Map.entry(Loai.LUA, 7), java.util.Map.entry(Loai.LUA, 8), java.util.Map.entry(Loai.MAU, 9))) {
			ItemStack ao = new ItemStack(Items.NETHERITE_CHESTPLATE);
			GiapHenXui.ghiMoi(ao, c.getKey(), c.getValue(), false);
			Sach.KetQua kq = Sach.thu(ao, sach("cuong_hoa", 16));
			boolean bi = c.getKey() == Loai.LUA && c.getValue() == 8;
			kiem("ao netherite " + c.getKey() + " +" + c.getValue() + (bi ? ": da cham tran, sach khong dung duoc" : ": van len duoc +" + (c.getValue() + 1)),
				bi ? kq == null : kq != null && GiapHenXui.doc(kq.mon()).getFirst().cap() == c.getValue() + 1, GiapHenXui.doc(ao) + " -> " + (kq == null ? null : GiapHenXui.doc(kq.mon())));
		}
		float[] dao = new float[2], ten = new float[2];
		int[] cap = {0, 10};
		for (int i = 0; i < 2; i++) {
			Nguoi x = nguoi(0);
			ItemStack k = new ItemStack(Items.IRON_SWORD);
			Sach.ghiCapVuKhi(k, cap[i]);
			x.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, k);
			dao[i] = mauMat(n -> n.playerAttack(x));
		}
		kiem("vu khi +10 nhan 1,4", dao[0] > 0 && gan(dao[1] / dao[0], 1.4, 0.01), dao[0] + " -> " + dao[1]);
		// đứng cuối và bắt lỗi riêng: lỗi ở phần cung không được nuốt các câu trên
		try {
			boolean mangCung = true;
			for (int i = 0; i < 2; i++) {
				Nguoi x = nguoi(0);
				ItemStack cung = new ItemStack(Items.BOW);
				Sach.ghiCapVuKhi(cung, cap[i]);
				// dựng thẳng mũi tên: BowItem hỏi getProjectile, mixin ống tên của Arcana Novum ném lỗi với người giả
				var muiTen = new net.minecraft.world.entity.projectile.arrow.Arrow(w, x, new ItemStack(Items.ARROW), cung);
				muiTen.setDeltaMovement(0, 0, 3); // vận tốc cung kéo căng; MCEndgame tính sát thương đạn = sức gốc × vận tốc, đứng yên là 0
				DamageSource nguon = w.damageSources().arrow(muiTen, x);
				ItemStack vk = nguon.getWeaponItem();
				mangCung &= vk != null && vk.is(Items.BOW) && Sach.capVuKhi(vk) == cap[i];
				ten[i] = mauMat(n -> nguon);
			}
			kiem("nguon sat thuong cua mui ten mang dung cay cung da ban", mangCung, "");
			kiem("mui ten tu cung +10 nhan 1,4", ten[0] > 0 && gan(ten[1] / ten[0], 1.4, 0.01), ten[0] + " -> " + ten[1]);
		} catch (RuntimeException e) {
			hong++;
			Bridge.LOG.error("[TuKiem] HONG mui ten tu cung +10: nem loi", e);
		}
	}

	/** Giáp như món huyền thoại boss thả (dqboss/PhanThuong.mon): tên màu, hai dòng mô tả, custom_data dq_boss. */
	private static ItemStack huyenThoai() {
		ItemStack s = new ItemStack(Items.NETHERITE_CHESTPLATE);
		s.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Áo thử").withStyle(x -> x.withColor(0xFF5500).withBold(true)));
		s.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(net.minecraft.network.chat.Component.literal("Lời món"), net.minecraft.network.chat.Component.literal("Huyền thoại, lấy từ boss thử"))));
		net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putString("dq_boss", "thu"));
		return s;
	}

	private void chuanDo() {
		boolean g12 = CongTac.bat("g12");
		try {
			CongTac.dat("g12", true);
			Nguoi p = nguoi(30);
			ItemStack moi = sach("cuong_hoa", 1);
			ItemStack cu = moi.copyWithCount(7);
			cu.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(net.minecraft.network.chat.Component.literal("Tối đa +5. Lên cấp n tốn n cuốn và 3 × n cấp kinh nghiệm."))));
			p.getInventory().setItem(5, cu.copy());
			p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, cu.copyWithCount(3));
			List<ItemStack> khac = new java.util.ArrayList<>();
			for (String ten : List.of("thanh_tay", "doi_menh", "khoa")) {
				ItemStack s = sach(ten, 2);
				s.set(DataComponents.LORE, cu.get(DataComponents.LORE));
				p.getInventory().setItem(10 + khac.size(), s.copy());
				khac.add(s);
			}
			p.getInventory().setItem(20, huyenThoai());
			p.getInventory().setItem(21, new ItemStack(Items.NETHERITE_CHESTPLATE));
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, huyenThoai());
			double mau = p.getMaxHealth();
			ChuanDo.quet(p);
			ItemStack o5 = p.getInventory().getItem(5), phu = p.getOffhandItem();
			kiem("sach mo ta cu chong duoc voi sach moi, giu so luong", ItemStack.isSameItemSameComponents(o5, moi) && o5.getCount() == 7 && ItemStack.isSameItemSameComponents(phu, moi) && phu.getCount() == 3,
				o5.getCount() + " + " + phu.getCount() + " " + o5.get(DataComponents.LORE));
			boolean nguyen = true;
			for (int i = 0; i < 3; i++) nguyen &= ItemStack.matches(p.getInventory().getItem(10 + i), khac.get(i));
			kiem("ba loai sach kia khong bi dung", nguyen, "");
			ItemStack ao = p.getInventory().getItem(20);
			var lore = ao.get(DataComponents.LORE).lines().stream().map(c -> c.getString()).toList();
			kiem("giap huyen thoai trong tui duoc ghi dung mot dong", GiapHenXui.laKieuMoi(ao) && GiapHenXui.doc(ao).equals(List.of(new Dong(Loai.MAU, true, 1.3, 0, false))), GiapHenXui.doc(ao));
			kiem("giu ten va hai dong mo ta huyen thoai", lore.size() == 3 && lore.subList(1, 3).equals(List.of("Lời món", "Huyền thoại, lấy từ boss thử"))
				&& ao.get(DataComponents.CUSTOM_NAME).equals(huyenThoai().get(DataComponents.CUSTOM_NAME)), ao.getHoverName().getString() + " " + lore);
			HieuUngGiap.capNhat(p); // server gọi mỗi giây
			kiem("ao huyen thoai dang mac nhan dong, khong can coi ra", p.getMaxHealth() > mau, mau + " -> " + p.getMaxHealth());
			kiem("giap khong co dq_boss khong duoc ghi dong", !GiapHenXui.coDong(p.getInventory().getItem(21)), GiapHenXui.doc(p.getInventory().getItem(21)));
			ItemStack lanMot = ao.copy();
			ChuanDo.quet(p);
			kiem("quet lan hai khong doi gi", ItemStack.matches(p.getInventory().getItem(20), lanMot), GiapHenXui.doc(p.getInventory().getItem(20)));
			AnvilMenu m;
			do {
				p = nguoi(30);
				m = datDe(false, p, lanMot.copy(), sach("cuong_hoa", 1));
				bam(m, 2, ContainerInput.PICKUP, p);
			} while (sut(false));
			kiem("giap huyen thoai Cuong Hoa len +1", GiapHenXui.doc(m.getCarried()).equals(List.of(new Dong(Loai.MAU, true, 1.3, 1, false))), GiapHenXui.doc(m.getCarried()));
			// sách mô tả cũ đã được đổi tên: lấy mô tả mới, giữ tên và số lượng
			var tenDat = net.minecraft.network.chat.Component.literal("Sách của tôi");
			ItemStack doiTen = cu.copyWithCount(4);
			doiTen.set(DataComponents.CUSTOM_NAME, tenDat);
			p = nguoi(0);
			p.getInventory().setItem(3, doiTen);
			ChuanDo.quet(p);
			ItemStack sau = p.getInventory().getItem(3);
			kiem("sach doi ten: mo ta moi, giu ten va so luong", sau.get(DataComponents.LORE).equals(moi.get(DataComponents.LORE)) && tenDat.equals(sau.get(DataComponents.CUSTOM_NAME)) && sau.getCount() == 4,
				sau.getCount() + " " + sau.getHoverName().getString() + " " + sau.get(DataComponents.LORE));
			ChuanDo.quet(p);
			kiem("sach doi ten: quet lan hai khong thay gi", p.getInventory().getItem(3) == sau, p.getInventory().getItem(3));
			CongTac.dat("g12", false);
			p = nguoi(0);
			p.getInventory().setItem(0, huyenThoai());
			ChuanDo.quet(p);
			kiem("tat g12 thi khong ghi dong", !GiapHenXui.coDong(p.getInventory().getItem(0)), GiapHenXui.doc(p.getInventory().getItem(0)));
		} finally {
			CongTac.dat("g12", g12);
		}
	}

	/** Hai người mở chung một đe Easy Anvils: người kia bấm lấy với số liệu cũ vẫn phải trả đủ sách và xp. */
	private void deChung() {
		Nguoi a;
		Nguoi b;
		AnvilMenu mb;
		AnvilMenu ma;
		do { // cả hai lần lấy phải trên đe còn nguyên, xem sut()
			w.setBlock(CHO, Blocks.AIR.defaultBlockState(), 2);
			a = nguoi(30);
			b = nguoi(30);
			mb = moDe(true, b);
			ma = moDe(true, a);
			ma.getSlot(0).set(new ItemStack(Items.IRON_SWORD));
			ma.getSlot(1).set(sach("cuong_hoa", 16));
			bam(ma, 2, ContainerInput.PICKUP, a);
			if (sut(true)) continue;
			ma.getSlot(0).set(ma.getCarried());
			ma.setCarried(ItemStack.EMPTY);
			bam(mb, 2, ContainerInput.PICKUP, b);
		} while (sut(true));
		kiem("nguoi thu hai tra du", Sach.capVuKhi(mb.getCarried()) == 2 && mb.getSlot(1).getItem().getCount() == 13 && b.experienceLevel == 24, "cap " + Sach.capVuKhi(mb.getCarried()) + ", con " + mb.getSlot(1).getItem().getCount() + " sach, xp " + b.experienceLevel);
		bam(ma, 2, ContainerInput.PICKUP, a);
		kiem("nguoi thu nhat khong lay them duoc", ma.getCarried().isEmpty(), ma.getCarried());
		w.setBlock(CHO, Blocks.AIR.defaultBlockState(), 2);
		w.getEntitiesOfClass(ItemEntity.class, new AABB(CHO).inflate(6)).forEach(Entity::discard);
	}

	// ---------- Hiệu lực ----------
	private void hieuLuc() {
		Nguoi p = nguoi(0);
		double mau = p.getMaxHealth();
		double chay = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
		Dong[] xau = {dong(Loai.MAU, false, 1.6), dong(Loai.CHAY, false, 1.6), dong(Loai.SANG, false, 1)};
		Dong[] tot = {new Dong(Loai.MAU, true, 1.6, 5, false), new Dong(Loai.CHAY, true, 1.6, 5, false), dong(Loai.DEM, true, 1)};
		Item[] bo = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
		EquipmentSlot[] o = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		for (int i = 0; i < 4; i++) p.setItemSlot(o[i], giap(bo[i], xau));
		HieuUngGiap.moiGiay(p);
		kiem("4 mon toan xau: mau >= 8, chay >= 70%", gan(p.getMaxHealth(), 8, 0.01) && gan(p.getAttributeValue(Attributes.MOVEMENT_SPEED) / chay, 0.7, 0.001) && p.hasEffect(MobEffects.GLOWING),
			"mau " + p.getMaxHealth() + ", chay " + p.getAttributeValue(Attributes.MOVEMENT_SPEED) / chay);
		for (int i = 0; i < 4; i++) p.setItemSlot(o[i], giap(bo[i], tot));
		HieuUngGiap.moiGiay(p);
		kiem("4 mon toan tot cham tran +10 mau, +20% chay", gan(p.getMaxHealth(), mau + 10, 0.01) && gan(p.getAttributeValue(Attributes.MOVEMENT_SPEED) / chay, 1.2, 0.001) && p.hasEffect(MobEffects.NIGHT_VISION) && !p.hasEffect(MobEffects.GLOWING),
			"mau " + p.getMaxHealth() + ", chay " + p.getAttributeValue(Attributes.MOVEMENT_SPEED) / chay);
		java.util.function.Predicate<net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute>> luu = t -> p.getAttribute(t).getPermanentModifiers().stream().anyMatch(x -> x.id().getNamespace().equals("quantri"));
		kiem("chi mau toi da duoc luu cung nguoi choi", luu.test(Attributes.MAX_HEALTH) && !luu.test(Attributes.MOVEMENT_SPEED), "");
		for (EquipmentSlot x : o) p.setItemSlot(x, ItemStack.EMPTY);
		HieuUngGiap.capNhat(p);
		kiem("coi ra la het", gan(p.getMaxHealth(), mau, 0.001) && gan(p.getAttributeValue(Attributes.MOVEMENT_SPEED), chay, 1e-9) && !p.hasEffect(MobEffects.NIGHT_VISION), "mau " + p.getMaxHealth());

		p.setItemSlot(EquipmentSlot.CHEST, giap(Items.NETHERITE_CHESTPLATE, new Dong(Loai.HOI, true, 1.6, 5, false), dong(Loai.DOI, false, 1.6), dong(Loai.LUA, true, 1)));
		p.setHealth(10);
		p.setRemainingFireTicks(100);
		for (int i = 0; i < 60; i++) HieuUngGiap.moiGiay(p);
		kiem("hoi mau 1 phut", gan(p.getHealth(), 10 + 9, 1.01), p.getHealth());
		kiem("khang lua ngan", p.hasEffect(MobEffects.FIRE_RESISTANCE) && p.getEffect(MobEffects.FIRE_RESISTANCE).getDuration() == 60, p.getEffect(MobEffects.FIRE_RESISTANCE));

		// Trung bình thực tế: 1.000 bộ netherite quay ngẫu nhiên không vượt trần
		double thap = 99;
		double cao = 0;
		for (int k = 0; k < 1000; k++) {
			for (int i = 0; i < 4; i++) {
				ItemStack s = new ItemStack(bo[i]);
				GiapHenXui.quay(s);
				p.setItemSlot(o[i], s);
			}
			HieuUngGiap.capNhat(p);
			thap = Math.min(thap, p.getMaxHealth());
			cao = Math.max(cao, p.getMaxHealth());
		}
		kiem("1000 bo netherite ngau nhien: mau trong 8..30", thap >= 8 && cao <= 30, thap + " .. " + cao);
	}

	// ---------- 3. Độ khó ----------
	private <T extends LivingEntity> T sinh(EntityType<T> t) {
		T e = t.create(w, EntitySpawnReason.COMMAND);
		e.setPos(CHO.getX() + 0.5, CHO.getY() + 3, CHO.getZ() + 0.5);
		return e;
	}

	private double matMau(LivingEntity nan, DamageSource s, float d) {
		float truoc = nan.getHealth();
		nan.hurtServer(w, s, d);
		return truoc - nan.getHealth();
	}

	private Arrow ten(Nguoi p, ItemStack cung) {
		Arrow a = new Arrow(w, p, new ItemStack(Items.ARROW), cung);
		a.setDeltaMovement(3, 0, 0);
		return a;
	}

	private void doKho() {
		TuKiemMoi.doKho(w);
		var nguon = w.damageSources();
		Map<String, ToDoubleFunction<Integer>> thu = new java.util.LinkedHashMap<>();
		thu.put("nguoi danh quai", b -> matMau(sinh(EntityTypes.CREEPER), nguon.playerAttack(nguoi(0)), 8));
		thu.put("nguoi chem that (Player.attack)", b -> {
			var c = sinh(EntityTypes.CREEPER);
			nguoi(0).attack(c);
			return 20 - c.getHealth();
		});
		thu.put("ten cua nguoi ban quai", b -> {
			Nguoi p = nguoi(0);
			return matMau(sinh(EntityTypes.CREEPER), nguon.arrow(ten(p, new ItemStack(Items.BOW)), p), 8);
		});
		thu.put("quai danh nguoi", b -> matMau(nguoi(0), nguon.mobAttack(sinh(EntityTypes.CREEPER)), 5));
		thu.put("quai no nguoi", b -> {
			var c = sinh(EntityTypes.CREEPER);
			return matMau(nguoi(0), nguon.explosion(c, c), 5);
		});
		thu.put("nguoi roi", b -> matMau(nguoi(0), nguon.fall(), 5));
		thu.put("quai roi", b -> matMau(sinh(EntityTypes.CREEPER), nguon.fall(), 8));
		thu.put("quai cham magma", b -> matMau(sinh(EntityTypes.CREEPER), nguon.hotFloor(), 8));
		thu.put("golem danh quai", b -> matMau(sinh(EntityTypes.CREEPER), nguon.mobAttack(sinh(EntityTypes.IRON_GOLEM)), 8));
		thu.put("quai danh golem", b -> matMau(sinh(EntityTypes.IRON_GOLEM), nguon.mobAttack(sinh(EntityTypes.CREEPER)), 8));
		thu.put("nguoi danh bo", b -> matMau(sinh(EntityTypes.COW), nguon.playerAttack(nguoi(0)), 4));
		Map<String, double[]> dung = Map.of("nguoi danh quai", new double[] {0.875, 0.75}, "nguoi chem that (Player.attack)", new double[] {0.875, 0.75}, "ten cua nguoi ban quai", new double[] {0.875, 0.75}, "quai danh nguoi", new double[] {1.2, 1.4}, "quai no nguoi", new double[] {1.2, 1.4});
		thu.forEach((ten, f) -> {
			double[] v = new double[3];
			for (int i = 0; i < 3; i++) {
				DoKho.epBac(i * 5);
				v[i] = f.applyAsDouble(i * 5);
			}
			double[] ky = dung.getOrDefault(ten, new double[] {1, 1});
			kiem(ten + " bac 0/5/10", v[0] > 0 && gan(v[1] / v[0], ky[0], 0.01) && gan(v[2] / v[0], ky[1], 0.01), java.util.Arrays.toString(v));
		});
		DoKho.epBac(10);
		var gan2 = sinh(EntityTypes.CREEPER);
		gan2.setHealth(2);
		Nguoi yeu = nguoi(0);
		yeu.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(2);
		yeu.attack(gan2);
		kiem("quai con 2 mau chet 1 don o bac 10", gan2.isDeadOrDying(), gan2.getHealth());
		DoKho.epBac(0);
		Nguoi p = nguoi(0);
		ItemStack cung = new ItemStack(Items.BOW);
		net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, cung, t -> t.putInt("giap_vk", 5));
		double thuong = matMau(sinh(EntityTypes.CREEPER), nguon.arrow(ten(p, new ItemStack(Items.BOW)), p), 8);
		double manh = matMau(sinh(EntityTypes.CREEPER), nguon.arrow(ten(p, cung), p), 8);
		kiem("cung +5 ban dau hon 20%", thuong > 0 && gan(manh / thuong, 1.2, 0.01), thuong + " -> " + manh);
	}

	private void spawner() {
		Nguoi p = nguoi(0);
		w.players().add(p); // lồng chỉ chạy khi có người ở gần
		List<LivingEntity> ra = new ArrayList<>();
		try {
			w.setBlock(CHO, Blocks.SPAWNER.defaultBlockState(), 2);
			var be = (SpawnerBlockEntity) w.getBlockEntity(CHO);
			be.setEntityId(EntityTypes.MAGMA_CUBE, w.getRandom());
			for (int i = 0; i < 2000 && ra.isEmpty(); i++) {
				be.getSpawner().serverTick(w, CHO);
				ra.addAll(w.getEntitiesOfClass(net.minecraft.world.entity.monster.cubemob.MagmaCube.class, new AABB(CHO).inflate(12)));
			}
			kiem("long sinh quai: co dau", !ra.isEmpty() && ra.getFirst().entityTags().contains(SatThuong.TU_SPAWNER), ra.size() + " con");
			int long1 = ra.size();
			w.setBlock(CHO, Blocks.TRIAL_SPAWNER.defaultBlockState(), 2);
			var tb = (TrialSpawnerBlockEntity) w.getBlockEntity(CHO);
			tb.setEntityId(EntityTypes.HUSK, w.getRandom());
			for (int i = 0; i < 200 && ra.size() == long1; i++) {
				tb.getTrialSpawner().spawnMob(w, CHO);
				ra.addAll(w.getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Husk.class, new AABB(CHO).inflate(12)));
			}
			kiem("long thu thach: co dau", ra.size() > long1 && ra.getLast().entityTags().contains(SatThuong.TU_SPAWNER), (ra.size() - long1) + " con");
		} finally {
			w.players().remove(p);
		}
		LivingEntity q = ra.getLast(); // husk từ lồng thử thách
		DoKho.epBac(0);
		double nguoiGoc = matMau(nguoi(0), w.damageSources().mobAttack(q), 5);
		q.damageCooldownTime = 0;
		double goc = matMau(q, w.damageSources().playerAttack(nguoi(0)), 8);
		q.setHealth(q.getMaxHealth());
		q.damageCooldownTime = 0;
		DoKho.epBac(10);
		double danhNguoi = matMau(nguoi(0), w.damageSources().mobAttack(q), 5);
		double biDanh = matMau(q, w.damageSources().playerAttack(nguoi(0)), 8);
		DoKho.epBac(0);
		kiem("quai tu long khong doi o bac 10", goc > 0 && gan(danhNguoi, nguoiGoc, 0.01) && gan(biDanh, goc, 0.01), danhNguoi + " / " + biDanh + " (goc " + nguoiGoc + " / " + goc + ")");
		ra.forEach(Entity::discard);
	}

	/** Runeforged không được đổi máu hay kích thước quái thường; modifier của Minecraft (xác sống đầu đàn...) thì giữ. */
	private void mauQuai() throws Exception {
		List<Mob> ds = new ArrayList<>();
		for (EntityType<? extends Mob> t : List.of(EntityTypes.ZOMBIE, EntityTypes.SPIDER, EntityTypes.CREEPER)) {
			for (int i = 0; i < 400; i++) {
				Mob e = sinh(t);
				e.finalizeSpawn(w, w.getCurrentDifficultyAt(CHO), i % 2 == 0 ? EntitySpawnReason.NATURAL : EntitySpawnReason.SPAWNER, null);
				w.addFreshEntity(e);
				ds.add(e);
			}
		}
		kiem("1200 zombie/nhen/creeper: khong con nao bi mod doi mau", ds.stream().noneMatch(TuKiem::biDoiMau), ds.stream().filter(TuKiem::biDoiMau).count() + " con");
		ds.forEach(Entity::discard);

		Mob cu = sinh(EntityTypes.ZOMBIE); // con khổng lồ có sẵn trong thế giới
		Class.forName("com.ultimatearpg.monster.ArpgMonsterLevelAccess").getMethod("ultimatearpg$setGiantVariant", boolean.class).invoke(cu, true);
		cu.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("runeforged", "giant_variant_max_health"), 20, AttributeModifier.Operation.ADD_VALUE));
		cu.setHealth(40);
		w.addFreshEntity(cu);
		kiem("khong lo cu nap lai ve mau thuong", !biDoiMau(cu) && cu.getHealth() <= 20, cu.getHealth() + "/" + cu.getMaxHealth());
		var tinhCap = Class.forName("com.ultimatearpg.monster.ArpgMonsterService").getDeclaredMethod("applyLevelScaling", LivingEntity.class, int.class, boolean.class);
		tinhCap.setAccessible(true);
		tinhCap.invoke(null, cu, 60, true);
		kiem("quai cap 60 khong them mau", !biDoiMau(cu), cu.getMaxHealth());
		cu.discard();
	}

	private static boolean biDoiMau(LivingEntity e) {
		return java.util.stream.Stream.of(Attributes.MAX_HEALTH, Attributes.SCALE).flatMap(a -> e.getAttribute(a).getModifiers().stream()).anyMatch(m -> !m.id().getNamespace().equals("minecraft"));
	}

	// ---------- 4. File cân bằng ----------
	private void canBang() throws Exception {
		Path f = Files.createTempFile("canbang", ".json");
		try {
			Files.writeString(f, "{\"vuKhi\": {\"minecraft:iron_sword\": 0.5, \"sai:item\": 1, \"minecraft:bow\": \"abc\"}, \"quai\": {\"minecraft:husk\": {\"mau\": 1.5, \"satThuong\": 1.2}, \"minecraft:zombie\": 5}}");
			Nguoi p = nguoi(0);
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(Items.IRON_SWORD));
			double donGoc = matMau(sinh(EntityTypes.CREEPER), w.damageSources().playerAttack(p), 8);
			CanBang.doc(f);
			double don = matMau(sinh(EntityTypes.CREEPER), w.damageSources().playerAttack(p), 8);
			kiem("vuKhi 0.5", gan(don / donGoc, 0.5, 0.01), donGoc + " -> " + don);
			var h = sinh(EntityTypes.HUSK);
			w.addFreshEntity(h);
			double lan1 = h.getMaxHealth();
			double mau1 = h.getHealth();
			var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, w.registryAccess());
			h.save(out);
			h.getAttribute(Attributes.MAX_HEALTH).removeModifier(Identifier.fromNamespaceAndPath("quantri", "canbang/mau"));
			double goc = h.getMaxHealth(); // các mod khác cũng đổi máu lúc sinh ra
			h.discard();
			var h2 = (LivingEntity) EntityType.loadEntityRecursive(TagValueInput.create(ProblemReporter.DISCARDING, w.registryAccess(), out.buildResult()), w, EntitySpawnReason.LOAD, e -> e);
			h2.setUUID(UUID.randomUUID());
			w.addFreshEntity(h2);
			kiem("quai.mau 1.5, nap lai khong cong don", gan(lan1 / goc, 1.5, 0.001) && gan(mau1, lan1, 0.01) && gan(h2.getMaxHealth(), lan1, 0.001), goc + " -> " + lan1 + " -> nap lai " + h2.getMaxHealth());
			double satThuong = matMau(nguoi(0), w.damageSources().mobAttack(h2), 5);
			Files.writeString(f, "{}");
			CanBang.doc(f);
			double nguoiGoc = matMau(nguoi(0), w.damageSources().mobAttack(h2), 5);
			kiem("quai.satThuong 1.2", gan(satThuong / nguoiGoc, 1.2, 0.02), nguoiGoc + " -> " + satThuong);
			h2.discard();
			Files.writeString(f, "{hong");
			CanBang.doc(f);
			kiem("file hong: bo qua, khong sap", CanBang.vuKhi(new ItemStack(Items.IRON_SWORD)) == 1, "");
		} finally {
			Files.delete(f);
			CanBang.doc();
		}
	}

	// ---------- Vùng bảo vệ ----------
	private static final BlockPos NGOAI = new BlockPos(8, 250, 170); // ngoài căn cứ 79 khối (enderman bị cấm nhấc cả trong vành 48 khối)

	private void dat(BlockPos o, net.minecraft.world.level.block.state.BlockState s) {
		w.setBlock(o, s, 2);
	}

	/** Chạy một việc như thể con này đang tick. */
	private static void nhu(Entity e, Runnable viec) {
		Entity cu = VungBaoVe.tac(e);
		try {
			viec.run();
		} finally {
			VungBaoVe.xong(cu);
		}
	}

	private int noVo(BlockPos o, Entity ai) {
		return noVo(o, ai, null);
	}

	/** Xếp 25 khối đất, cho nổ (trong lúc con "dangTick" đang tick, nếu có), đếm khối vỡ. */
	private int noVo(BlockPos o, Entity ai, Entity dangTick) {
		for (BlockPos p : BlockPos.betweenClosed(o.offset(-2, -1, -2), o.offset(2, -1, 2))) dat(p, Blocks.DIRT.defaultBlockState());
		Runnable no = () -> w.explode(ai, o.getX() + 0.5, o.getY() + 0.5, o.getZ() + 0.5, 4, true, ai instanceof Mob ? net.minecraft.world.level.Level.ExplosionInteraction.MOB : net.minecraft.world.level.Level.ExplosionInteraction.TNT);
		if (dangTick != null) nhu(dangTick, no);
		else no.run();
		int con = 0;
		for (BlockPos p : BlockPos.betweenClosed(o.offset(-2, -1, -2), o.offset(2, -1, 2))) if (w.getBlockState(p).is(Blocks.DIRT)) con++;
		for (BlockPos p : BlockPos.betweenClosed(o.offset(-2, -1, -2), o.offset(2, 1, 2))) dat(p, Blocks.AIR.defaultBlockState());
		return 25 - con;
	}

	private <T extends Entity> T o(T e, BlockPos p) {
		e.setPos(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
		return e;
	}

	/** Điểm hồi sinh nằm dưới mái: phải ra đúng chỗ, không lên nóc. */
	private void hoiSinh() throws Exception {
		BlockPos p = CHO.offset(4, 0, 4);
		var luat = net.minecraft.world.level.gamerules.GameRules.RESPAWN_RADIUS;
		int cu = w.getGameRules().get(luat);
		dat(p.below(), Blocks.STONE.defaultBlockState());
		dat(p.above(5), Blocks.STONE.defaultBlockState());
		w.getGameRules().set(luat, 0, w.getServer());
		var v = net.minecraft.server.level.PlayerSpawnFinder.findSpawn(w, p).get();
		w.getGameRules().set(luat, cu, w.getServer());
		dat(p.below(), Blocks.AIR.defaultBlockState());
		dat(p.above(5), Blocks.AIR.defaultBlockState());
		kiem("hoi sinh dung diem, khong len noc", v.distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(p)) < 0.01, v);
	}

	private void donDo(BlockPos p) {
		w.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(12)).forEach(Entity::discard);
	}

	private boolean coDo(BlockPos p) {
		return !w.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(4)).isEmpty();
	}

	private void vungBaoVe() throws Exception {
		w.setChunkForced(NGOAI.getX() >> 4, NGOAI.getZ() >> 4, true);
		w.getChunk(NGOAI);
		var khi = Blocks.AIR.defaultBlockState();
		var da = Blocks.STONE.defaultBlockState();
		BlockPos b = CHO.offset(0, 6, 0);
		int trong = noVo(b, o(sinh(EntityTypes.CREEPER), b)), ngoai = noVo(NGOAI, o(sinh(EntityTypes.CREEPER), NGOAI)), nguoi = noVo(b, nguoi(0));
		kiem("creeper no trong vung: 0 khoi vo", trong == 0, trong);
		kiem("creeper no ngoai vung: vo nhu thuong", ngoai > 0, ngoai);
		kiem("nguoi choi no trong vung: vo nhu thuong", nguoi > 0, nguoi);
		var tnt = new net.minecraft.world.entity.item.PrimedTnt(w, b.getX(), b.getY(), b.getZ(), nguoi(0));
		kiem("TNT nguoi choi cham: vo nhu thuong", noVo(b, tnt) > 0, "");
		var tntQuai = new net.minecraft.world.entity.item.PrimedTnt(w, b.getX(), b.getY(), b.getZ(), o(sinh(EntityTypes.SKELETON), b));
		int tq = noVo(b, tntQuai);
		kiem("TNT do quai cham: 0 khoi vo", tq == 0, tq);

		// mũi tên của skeleton kích nổ pha lê (nguồn nổ là pha lê): không vỡ, không rơi đồ nhân đôi
		var xuong = o(sinh(EntityTypes.SKELETON), b);
		var phaLe = o(new net.minecraft.world.entity.boss.enderdragon.EndCrystal(w, b.getX(), b.getY(), b.getZ()), b);
		donDo(b);
		int pl = noVo(b, phaLe, xuong);
		kiem("pha le no do quai ban: 0 khoi vo, khong roi do", pl == 0 && !coDo(b), pl + " " + coDo(b));
		kiem("pha le no khong do quai: vo nhu thuong", noVo(b, phaLe) > 0, "");
		// TNT do quái châm, quái mất trước khi nổ
		var tntMoCoi = new net.minecraft.world.entity.item.PrimedTnt(w, b.getX(), b.getY(), b.getZ(), xuong);
		VungBaoVe.khiVaoTheGioi(tntMoCoi);
		xuong.discard();
		int mc = noVo(b, tntMoCoi);
		kiem("TNT do quai cham, quai da mat: 0 khoi vo", mc == 0, mc);
		// đạn vô chủ từ máy bắn: như thường
		var dan = o(EntityTypes.SMALL_FIREBALL.create(w, EntitySpawnReason.COMMAND), b);
		VungBaoVe.khiVaoTheGioi(dan);
		nhu(dan, () -> w.setBlock(b, Blocks.STONE.defaultBlockState(), 2));
		kiem("dan tu may ban: nhu thuong", w.getBlockState(b).is(Blocks.STONE), w.getBlockState(b));
		dat(b, khi);

		var wither = o(sinh(EntityTypes.WITHER), b);
		donDo(b);
		dat(b, da);
		boolean[] kq = new boolean[1];
		nhu(wither, () -> kq[0] = w.destroyBlock(b, true, wither));
		boolean roi = coDo(b);
		kiem("wither pha: con nguyen, khong roi do", !kq[0] && !roi && w.getBlockState(b).is(Blocks.STONE), w.getBlockState(b));
		dat(NGOAI, da);
		nhu(wither, () -> w.destroyBlock(NGOAI, false, wither));
		kiem("wither pha ngoai vung: vo", w.getBlockState(NGOAI).isAir(), w.getBlockState(NGOAI));
		kiem("nguoi choi pha", w.destroyBlock(b, false, nguoi(0)) && w.getBlockState(b).isAir(), "");
		nhu(nguoi(0), () -> w.setBlock(b, da, 3));
		kiem("nguoi choi dat", w.getBlockState(b).is(Blocks.STONE), "");

		var ender = o(sinh(EntityTypes.ENDERMAN), b);
		var gr = net.minecraft.world.level.gamerules.GameRules.MOB_GRIEFING;
		nhu(ender, () -> kq[0] = w.getGameRules().get(gr));
		boolean n = kq[0];
		nhu(o(sinh(EntityTypes.ZOMBIE), b), () -> kq[0] = w.getGameRules().get(gr));
		kiem("enderman thay cam pha, zombie va khi khong tick thi khong", !n && kq[0] && w.getGameRules().get(gr), n + " " + kq[0]);
		// chạy thật mục tiêu nhấc khối của enderman, có và không có vùng bảo vệ
		kiem("enderman nhac khoi: trong vung khong, ngoai vung co", !nhacKhoi(b) && nhacKhoi(NGOAI), "");

		var ruong = Blocks.FARMLAND.defaultBlockState();
		dat(b, ruong);
		nhu(sinh(EntityTypes.COW), () -> w.setBlock(b, Blocks.DIRT.defaultBlockState(), 3));
		kiem("bo giam ruong: con ruong", w.getBlockState(b).is(Blocks.FARMLAND), w.getBlockState(b));
		dat(b, Blocks.GRASS_BLOCK.defaultBlockState());
		nhu(sinh(EntityTypes.SHEEP), () -> w.setBlock(b, Blocks.DIRT.defaultBlockState(), 2));
		kiem("cuu an co: thanh dat", w.getBlockState(b).is(Blocks.DIRT), w.getBlockState(b));
		dat(b, khi);
		nhu(sinh(EntityTypes.BLAZE), () -> w.setBlock(b, Blocks.FIRE.defaultBlockState(), 2));
		kiem("blaze phong lua: khong chay", w.getBlockState(b).isAir(), w.getBlockState(b));
		nhu(sinh(EntityTypes.SNOW_GOLEM), () -> w.setBlock(b, Blocks.SNOW.defaultBlockState(), 2));
		kiem("nguoi tuyet rai tuyet: duoc", w.getBlockState(b).is(Blocks.SNOW), w.getBlockState(b));
		var lua = Blocks.WHEAT.defaultBlockState();
		dat(b, lua);
		nhu(sinh(EntityTypes.VILLAGER), () -> w.destroyBlock(b, false));
		kiem("dan lang gat lua: duoc", w.getBlockState(b).isAir(), w.getBlockState(b));
		dat(b, lua);
		nhu(sinh(EntityTypes.RAVAGER), () -> w.destroyBlock(b, false));
		kiem("ravager pha lua: khong", w.getBlockState(b).is(Blocks.WHEAT), w.getBlockState(b));
		var tam = Blocks.STONE_PRESSURE_PLATE.defaultBlockState();
		dat(b, tam);
		nhu(sinh(EntityTypes.ZOMBIE), () -> w.setBlock(b, tam.setValue(net.minecraft.world.level.block.PressurePlateBlock.POWERED, true), 2));
		kiem("zombie dam tam ap suat: van nhan", w.getBlockState(b).getValue(net.minecraft.world.level.block.PressurePlateBlock.POWERED), "");
		var trung = Blocks.TURTLE_EGG.defaultBlockState().setValue(net.minecraft.world.level.block.TurtleEggBlock.EGGS, 3);
		dat(b, trung);
		nhu(sinh(EntityTypes.ZOMBIE), () -> w.setBlock(b, trung.setValue(net.minecraft.world.level.block.TurtleEggBlock.EGGS, 2), 2));
		kiem("zombie dam trung rua: con du 3", w.getBlockState(b).getValue(net.minecraft.world.level.block.TurtleEggBlock.EGGS) == 3, "");
		// creeper thật, tick thật qua ServerLevel
		dat(b, khi);
		for (BlockPos p : BlockPos.betweenClosed(b.offset(-2, -1, -2), b.offset(2, -1, 2))) dat(p, da);
		var c = o(sinh(EntityTypes.CREEPER), b);
		w.addFreshEntity(c);
		c.ignite();
		for (int i = 0; i < 60 && !c.isRemoved(); i++) w.tickNonPassenger(c);
		int con = 0;
		for (BlockPos p : BlockPos.betweenClosed(b.offset(-2, -1, -2), b.offset(2, -1, 2))) if (w.getBlockState(p).is(Blocks.STONE)) con++;
		kiem("creeper that tu no trong vung: 25/25 khoi con", c.isRemoved() && con == 25, c.isRemoved() + " " + con);
		for (BlockPos p : BlockPos.betweenClosed(b.offset(-2, -1, -2), b.offset(2, 1, 2))) dat(p, khi);
		w.setChunkForced(NGOAI.getX() >> 4, NGOAI.getZ() >> 4, false);
	}

	/** Enderman đứng giữa đất thử nhấc khối tối đa 4000 lần. */
	private boolean nhacKhoi(BlockPos b) throws Exception {
		dat(b.below(), Blocks.STONE.defaultBlockState());
		for (BlockPos p : BlockPos.betweenClosed(b.offset(-2, 0, -2), b.offset(2, 0, 2))) if (!p.equals(b)) dat(p, Blocks.DIRT.defaultBlockState()); // enderman nhấc khối từ ngang chân trở lên
		var e = o(sinh(EntityTypes.ENDERMAN), b);
		boolean co = false;
		// chạy thẳng mục tiêu nhấc khối của trò chơi; tick cả con thì nó dịch chuyển đi chỗ khác
		var f = Mob.class.getDeclaredField("goalSelector");
		f.setAccessible(true);
		var nhac = ((net.minecraft.world.entity.ai.goal.GoalSelector) f.get(e)).getAvailableGoals().stream().map(g -> g.getGoal())
			.filter(g -> g.getClass().getSimpleName().equals("EndermanTakeBlockGoal")).findFirst().orElseThrow();
		for (int i = 0; i < 4000 && !co; i++) {
			nhu(e, () -> {
				if (nhac.canUse()) nhac.tick();
			});
			co = e.getCarriedBlock() != null;
		}
		e.discard();
		int con = 0;
		dat(b.below(), Blocks.AIR.defaultBlockState());
		for (BlockPos p : BlockPos.betweenClosed(b.offset(-2, 0, -2), b.offset(2, 0, 2))) {
			if (w.getBlockState(p).is(Blocks.DIRT)) con++;
			dat(p, Blocks.AIR.defaultBlockState());
		}
		Bridge.LOG.info("[TuKiem] enderman {}: nhac {}, con {}/24 dat", b, co, con);
		return co;
	}

	// ---------- 5. Dân làng ----------
	/** Sinh quái bằng NBT như datapack sinh, có thể kèm người đánh rồi giết bằng đòn của người chơi. */
	private LivingEntity quai(String nbt) throws Exception {
		var tag = net.minecraft.nbt.TagParser.parseCompoundFully(nbt);
		var e = (LivingEntity) EntityType.loadEntityRecursive(tag, w, new net.minecraft.world.entity.EntitySpawnRequest(net.minecraft.world.entity.EntitySpawnReason.COMMAND, false), x -> {
			x.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 0.5, 0, 0);
			return x;
		});
		w.addFreshEntity(e);
		return e;
	}

	/** MCEndgame tính sát thương từ chỉ số của người đánh, bỏ qua con số truyền vào hurtServer. */
	private void giet(LivingEntity e, Nguoi p) {
		p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(100000);
		var nguon = w.damageSources().playerAttack(p);
		int lan = 0;
		StringBuilder ke = new StringBuilder();
		while (!e.isDeadOrDying() && !e.isRemoved() && lan++ < 20) { // vài quái né hoặc miễn đòn lúc mới xuất hiện
			e.setHealth(1);
			e.damageCooldownTime = 0;
			boolean trung = e.hurtServer(w, nguon, 100000);
			if (lan < 4) ke.append(trung).append(' ').append(e.getHealth()).append("; ");
		}
		if (lan > 1 || !e.isDeadOrDying()) Bridge.LOG.info("[TuKiem] {} trung sau {} don: {} chet {}, mat {}, mien {}, nguoi song {}", e.getType(), lan, ke, e.isDeadOrDying(), e.getRemovalReason(), e.isInvulnerableTo(w, nguon), p.isAlive());
		p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(8);
		e.discard();
	}

	private void timBoss() throws Exception {
		int coTrongFile = com.google.gson.JsonParser.parseString(Files.readString(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("quantri-boss.json"))).getAsJsonObject().getAsJsonArray("boss").size();
		kiem("doc du boss trong quantri-boss.json", TimBoss.soBoss() == coTrongFile && coTrongFile > 0, TimBoss.soBoss() + "/" + coTrongFile);
		Map<String, String> mau = new java.util.LinkedHashMap<>();
		mau.put("rong_ender", "{id:'minecraft:ender_dragon',NoAI:1b}");
		mau.put("enderia", "{id:'minecraft:ender_dragon',NoAI:1b,CustomName:'Enderia'}");
		mau.put("wither", "{id:'minecraft:wither',NoAI:1b}");
		mau.put("warden", "{id:'minecraft:warden',NoAI:1b}");
		mau.put("nul_construct", "{id:'arcananovum:nul_construct',NoAI:1b}");
		mau.put("wildfire", "{id:'friendsandfoes:wildfire',NoAI:1b}");
		mau.put("ho_ve_co_dai", "{id:'minecraft:elder_guardian',NoAI:1b}");
		mau.put("doppelganger", "{id:'lost_relics:doppelganger',NoAI:1b,MirrorDemon:1b}");
		mau.put("golem_da_do", "{id:'minecraft:iron_golem',NoAI:1b,Tags:['SRG.RedstoneGolem']}");
		mau.put("quai_da_do", "{id:'minecraft:iron_golem',NoAI:1b,Tags:['SRG.RedstoneMonstrosity']}");
		mau.put("bang_chien_binh", "{id:'minecraft:stray',NoAI:1b,Tags:['icew.hitbox'],Health:600f,attributes:[{id:'minecraft:max_health',base:600}]}");
		mau.put("bang_chien_binh_bac_thay", "{id:'minecraft:stray',NoAI:1b,Tags:['icew.hitbox'],Health:900f,attributes:[{id:'minecraft:max_health',base:900}]}");
		mau.put("pumpkillager", "{id:'minecraft:villager',NoAI:1b,Tags:['pumpkillagersquest.finalform']}");
		mau.put("octavia", "{id:'minecraft:spider',NoAI:1b,CustomName:{text:'Mater Octavia',color:'red'},attributes:[{id:'minecraft:max_health',base:600}]}");
		mau.put("fidelis", "{id:'minecraft:cave_spider',NoAI:1b,CustomName:{text:'Pater Fidelis',color:'red'},attributes:[{id:'minecraft:max_health',base:400}]}");
		mau.put("giam_muc", "{id:'minecraft:illusioner',NoAI:1b,CustomName:'Magister Occultus ',attributes:[{id:'minecraft:max_health',base:100}]}");
		mau.put("ve_binh_thap", "{id:'minecraft:wither_skeleton',NoAI:1b,CustomName:'Tower Guardian',attributes:[{id:'minecraft:max_health',base:200}]}");
		mau.put("trum_phantom", "{id:'minecraft:phantom',NoAI:1b,Tags:['dnt_phantom_boss_ominous']}");
		mau.put("trum_shulker", "{id:'minecraft:shulker',NoAI:1b,Tags:['dnt_shulker_boss']}");
		mau.put("trum_breeze", "{id:'minecraft:breeze',NoAI:1b,Tags:['dnt_breeze_boss']}");
		mau.put("trum_ghast", "{id:'minecraft:ghast',NoAI:1b,Tags:['dnt_ghast_boss']}");
		mau.put("trum_nhen_doc", "{id:'minecraft:cave_spider',NoAI:1b,Tags:['dnt_cave_spider_boss']}");
		for (String t : List.of("thar_zul", "thal_veyra", "beastweaver", "arachne", "bonecrusher", "elf_duelist", "beakburn")) mau.put(t, "{id:'mcendgame:" + t + "',NoAI:1b}");
		Nguoi p = nguoi(0);
		double goc = p.getMaxHealth();
		int tong = 0;
		for (var m : mau.entrySet()) {
			try {
				LivingEntity e = quai(m.getValue());
				var b = TimBoss.tim(e);
				double truoc = p.getMaxHealth();
				giet(e, p);
				boolean dung = b != null && b.ma().equals(m.getKey()) && gan(p.getMaxHealth() - truoc, b.mau(), 1e-6);
				if (b != null) tong += b.mau();
				kiem("ha " + m.getKey(), dung, (b == null ? "khong nhan ra" : b.ma()) + ", mau " + truoc + " -> " + p.getMaxHealth());
			} catch (Exception | LinkageError x) {
				kiem("ha " + m.getKey(), false, x.toString());
			}
		}
		double du = p.getMaxHealth();
		kiem("tong mau dung", gan(du, goc + tong, 1e-6), goc + " + " + tong + " = " + du);
		giet(quai(mau.get("wither")), p);
		kiem("ha lai boss cu khong cong nua", gan(p.getMaxHealth(), du, 1e-6), p.getMaxHealth());
		Nguoi q = nguoi(0);
		for (String t : List.of("{id:'minecraft:iron_golem'}", "{id:'minecraft:iron_golem',PlayerCreated:1b,Tags:['SRG.RedstoneGolem']}", "{id:'lost_relics:doppelganger',NoAI:1b}", "{id:'minecraft:zombie'}", "{id:'minecraft:stray'}", "{id:'minecraft:wither_skeleton',CustomName:'Tower Guardian'}", "{id:'minecraft:ghast',Tags:['dnt_ghast_boss_child']}", "{id:'minecraft:cave_spider',attributes:[{id:'minecraft:max_health',base:500}]}")) giet(quai(t), q);
		kiem("quai thuong khong cong", gan(q.getMaxHealth(), goc, 1e-6), q.getMaxHealth());
		// Hai người cùng đánh: người góp nhiều được, người góp không đáng kể thì không
		Nguoi a = nguoi(0);
		Nguoi it = nguoi(0);
		LivingEntity e = quai("{id:'minecraft:iron_golem',NoAI:1b,Tags:['SRG.RedstoneMonstrosity'],Health:1500f,attributes:[{id:'minecraft:max_health',base:1500}]}");
		a.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1000);
		e.hurtServer(w, w.damageSources().playerAttack(a), 200);
		kiem("nguoi gop danh trung", e.getHealth() < 1455 && e.getHealth() > 1, e.getHealth());
		e.damageCooldownTime = 0;
		e.hurtServer(w, w.damageSources().playerAttack(it), 5);
		giet(e, q);
		TimBoss.apDung(a);
		TimBoss.apDung(it);
		kiem("cung danh thi cung duoc", gan(a.getMaxHealth(), goc + 2, 1e-6) && gan(q.getMaxHealth(), goc + 2, 1e-6) && gan(it.getMaxHealth(), goc, 1e-6), a.getMaxHealth() + " / " + q.getMaxHealth() + " / " + it.getMaxHealth());
		// Mặc giáp cộng máu chồng lên, cởi ra còn nguyên phần boss
		p.setItemSlot(EquipmentSlot.CHEST, giap(Items.NETHERITE_CHESTPLATE, dong(Loai.MAU, true, 1)));
		HieuUngGiap.capNhat(p);
		boolean chong = p.getMaxHealth() > du;
		p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		HieuUngGiap.capNhat(p);
		kiem("giap cong rieng, coi ra con mau boss", chong && gan(p.getMaxHealth(), du, 1e-6) && p.getAttribute(Attributes.MAX_HEALTH).getPermanentModifiers().stream().anyMatch(x -> x.id().equals(TimBoss.MA)), p.getMaxHealth());
		for (Nguoi x : List.of(p, q, a, it)) TimBoss.quen(x.getUUID());
	}

	private void danLang() {
		int tong = 0;
		int mendingThuong = 0;
		int mendingBac5 = 0;
		int thuThu5 = 0;
		int giaThap = 99;
		int giaCao = 0;
		int trongRong = 0;
		var kimCuong = new HashSet<String>();
		for (var nghe : BuiltInRegistries.VILLAGER_PROFESSION.listElements().toList()) {
			String ten = nghe.key().identifier().getPath();
			boolean thuThu = ten.equals("librarian");
			for (int bac = 1; bac <= 5; bac++) {
				if (nghe.value().getTrades(bac) == null) continue;
				for (int k = 0; k < (thuThu ? 400 : ten.equals("cartographer") ? 2 : 200); k++) {
					Villager v = sinh(EntityTypes.VILLAGER);
					v.setVillagerData(new VillagerData(v.getVillagerData().type(), nghe, bac));
					MerchantOffers ds = v.getOffers();
					if (ds.isEmpty()) trongRong++;
					boolean co = false;
					for (MerchantOffer of : ds) {
						tong++;
						if (DanLang.laDoKimCuong(of.getResult())) kimCuong.add(nghe.key().identifier() + "/" + bac + " " + of.getResult());
						if (!DanLang.coMending(of.getResult())) continue;
						co = true;
						if (!thuThu || bac < 5) mendingThuong++;
						giaThap = Math.min(giaThap, of.getBaseCostA().getCount());
						giaCao = Math.max(giaCao, of.getBaseCostA().getCount());
					}
					if (thuThu && bac == 5) {
						thuThu5++;
						if (co) mendingBac5++;
					}
				}
			}
		}
		kiem("trao doi moi: khong do kim cuong", kimCuong.isEmpty() && trongRong == 0, tong + " trao doi, " + trongRong + " danh sach rong, " + kimCuong);
		kiem("Mending chi o thu thu bac 5, 48-64 emerald", mendingThuong == 0 && mendingBac5 > 0 && giaThap >= 48 && giaCao <= 64, mendingBac5 + "/" + thuThu5 + " thu thu bac 5, gia " + giaThap + ".." + giaCao + ", bac duoi " + mendingThuong);

		// Dân làng cũ
		Villager v = sinh(EntityTypes.VILLAGER);
		var librarian = BuiltInRegistries.VILLAGER_PROFESSION.listElements().filter(x -> x.key().identifier().getPath().equals("librarian")).findFirst().orElseThrow();
		v.setVillagerData(new VillagerData(v.getVillagerData().type(), librarian, 2));
		ItemStack mending = new ItemStack(Items.ENCHANTED_BOOK);
		net.minecraft.world.item.enchantment.EnchantmentHelper.updateEnchantments(mending, e -> e.set(w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.MENDING), 1));
		MerchantOffers cu = new MerchantOffers();
		cu.add(new MerchantOffer(new ItemCost(Items.EMERALD, 10), java.util.Optional.of(new ItemCost(Items.BOOK)), mending, 3, 12, 5, 0.2F));
		cu.add(new MerchantOffer(new ItemCost(Items.EMERALD, 20), new ItemStack(Items.DIAMOND_PICKAXE), 3, 5, 0.2F));
		cu.add(new MerchantOffer(new ItemCost(Items.DIAMOND, 1), new ItemStack(Items.EMERALD), 12, 5, 0.05F));
		v.setOffers(cu);
		w.addFreshEntity(v);
		var ds = v.getOffers();
		int gia = ds.getFirst().getBaseCostA().getCount();
		kiem("dan lang cu: bo cuoc kim cuong, nang gia Mending, giu mua kim cuong", ds.size() == 2 && gia >= 48 && gia <= 64 && ds.getFirst().getCostB().is(Items.BOOK) && ds.get(1).getResult().is(Items.EMERALD), ds.size() + " trao doi, Mending " + gia);
		for (int i = 0; i < 40; i++) ds.getFirst().increaseUses();
		kiem("infinitetrading van ban khong gioi han", !ds.getFirst().isOutOfStock(), ds.getFirst().getUses() + "/" + ds.getFirst().getMaxUses());
		v.setOffers(null);
		kiem("trade-cycling (xoa roi sinh lai) van ra trao doi", !v.getOffers().isEmpty(), v.getOffers().size());
		v.discard();
	}
}
