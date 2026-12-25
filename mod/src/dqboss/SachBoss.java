package dqboss;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dqchung.CongTac;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.phys.Vec3;

/** Sách săn boss và lệnh /boss. */
final class SachBoss {
	private static final String DAU = "dq_boss_sach";
	private static final String MOI = "dq_sach";

	private SachBoss() {}

	// ---------- Chữ ----------
	private static final java.util.Map<Item, String> TEN = java.util.Map.ofEntries(
		java.util.Map.entry(Items.GOLDEN_APPLE, "Táo Vàng"), java.util.Map.entry(Items.BONE_MEAL, "Bột Xương"), java.util.Map.entry(Items.GLOW_BERRIES, "Quả Mọng Phát Sáng (Glow Berries)"),
		java.util.Map.entry(Items.COMPASS, "La Bàn"), java.util.Map.entry(Items.TNT, "TNT"), java.util.Map.entry(Items.COAL, "Than"),
		java.util.Map.entry(Items.GOLDEN_CARROT, "Cà Rốt Vàng"), java.util.Map.entry(Items.GOLD_INGOT, "Thỏi Vàng"), java.util.Map.entry(Items.ROTTEN_FLESH, "Thịt Thối"),
		java.util.Map.entry(Items.PUMPKIN_PIE, "Bánh Bí Ngô"), java.util.Map.entry(Items.JACK_O_LANTERN, "Đèn Bí Ngô (Jack o'Lantern)"), java.util.Map.entry(Items.IRON_INGOT, "Thỏi Sắt"),
		java.util.Map.entry(Items.COOKED_PORKCHOP, "Thịt Heo Nướng"), java.util.Map.entry(Items.CRIMSON_FUNGUS, "Nấm Crimson"),
		java.util.Map.entry(Items.SNOWBALL, "Cầu Tuyết"), java.util.Map.entry(Items.BLUE_ICE, "Băng Xanh"), java.util.Map.entry(Items.DIAMOND, "Kim Cương"),
		java.util.Map.entry(Items.FEATHER, "Lông Vũ"), java.util.Map.entry(Items.LIGHTNING_ROD.weathering().unaffected(), "Cột Thu Lôi (Lightning Rod)"), java.util.Map.entry(Items.PHANTOM_MEMBRANE, "Màng Phantom"),
		java.util.Map.entry(Items.NAUTILUS_SHELL, "Vỏ Ốc Anh Vũ (Nautilus Shell)"), java.util.Map.entry(Items.PRISMARINE_CRYSTALS, "Tinh Thể Prismarine"),
		java.util.Map.entry(Items.POPPED_CHORUS_FRUIT, "Quả Chorus Nung (Popped Chorus Fruit)"), java.util.Map.entry(Items.PURPUR_BLOCK, "Khối Purpur"), java.util.Map.entry(Items.ENDER_PEARL, "Ngọc Ender"),
		java.util.Map.entry(Items.ECHO_SHARD, "Mảnh Vang Vọng (Echo Shard)"), java.util.Map.entry(Items.SCULK, "Khối Sculk"),
		java.util.Map.entry(Items.BLAZE_ROD, "Que Quỷ Lửa (Blaze Rod)"), java.util.Map.entry(Items.WITHER_SKELETON_SKULL, "Đầu Lâu Wither"), java.util.Map.entry(Items.MAGMA_CREAM, "Kem Magma (Magma Cream)"),
		java.util.Map.entry(Items.ENDER_EYE, "Mắt Ender"), java.util.Map.entry(Items.SHULKER_SHELL, "Vỏ Shulker"), java.util.Map.entry(Items.END_CRYSTAL, "Pha Lê End"),
		java.util.Map.entry(Items.CRYING_OBSIDIAN, "Obsidian Khóc (Crying Obsidian)"));

	static String tenMon(Item i) {
		String t = TEN.get(i);
		return t != null ? t : new ItemStack(i).getHoverName().getString();
	}

	static String leVat(LoaiBoss l) {
		return "1 " + tenMon(l.camTay) + ", " + l.leVat.stream().map(v -> v.so() + " " + tenMon(v.mon())).collect(Collectors.joining(", "));
	}

	private static String mang(LoaiBoss l) {
		return l.leVat.stream().map(v -> v.so() + " " + tenMon(v.mon())).collect(Collectors.joining(", "));
	}

	private static String sao(LoaiBoss l) {
		int n = 1 + l.ordinal() * 5 / LoaiBoss.values().length;
		return "★".repeat(n) + "☆".repeat(5 - n);
	}

	// ---------- Sách ----------
	private static MutableComponent chu(String s) {
		return Component.literal(s).withStyle(x -> x.withBold(false).withColor(ChatFormatting.BLACK));
	}

	private static MutableComponent dam(String s, int rgb) {
		return Component.literal(s).withStyle(x -> x.withBold(true).withColor(rgb));
	}

	/** Chữ trên trang giấy sáng nên màu boss phải tối bớt mới đọc được. */
	private static int toi(int rgb) {
		int r = (rgb >> 16 & 255) * 5 / 9;
		int g = (rgb >> 8 & 255) * 5 / 9;
		int b = (rgb & 255) * 5 / 9;
		return r << 16 | g << 8 | b;
	}

	static List<Component> trang(LoaiBoss l) {
		int m = toi(l.rgb);
		return List.of(
			Component.empty().append(dam(l.ten + "\n", m)).append(chu(sao(l) + "  " + (int) CauHinh.cua(l).mau() + " máu\n\n")).append(dam("Nơi gọi: ", m)).append(chu(l.noi.moTa + ".\n\n"))
				.append(dam("Cầm: ", m)).append(chu(tenMon(l.camTay) + "\n")).append(dam("Mang theo: ", m)).append(chu(mang(l))),
			Component.empty().append(dam("Mẹo\n", m)).append(chu(l.meo)));
	}

	static ItemStack sach() {
		List<Filterable<Component>> t = new ArrayList<>();
		t.add(Filterable.passThrough(Component.empty().append(dam("Sổ Tay Săn Boss\n\n", 0x7A1F1F)).append(chu("12 boss, dễ tới khó.\n\nCách gọi:\n1. Tới đúng nơi, đặt một khối " + tenMon(Items.CRYING_OBSIDIAN) + ".\n2. Bỏ lễ vật trong túi, tay cầm vật dẫn.\n3. Ngồi (Shift) và chuột phải vào khối đó hai lần."))));
		String biet = CongTac.bat("g10")
			? "Đánh 3% máu boss, hoặc ở gần 60 giây, là có phần.\n\nQuà đủ mỗi con 10 ngày game một lần. Dìu bạn hạ lần đầu thì có ngay. Sách được chọn 1 trong 3.\n\nDìu bạn mới, boss trâu thêm rất ít.\n\nBạn ngồi quanh bàn góp lễ vật được."
			: "Máu boss tăng theo số người. Góp từ 3% sát thương là có phần thưởng riêng.\n\nLần đầu hạ mỗi con chắc chắn có món huyền thoại.\n\nBoss hiếm khi tự tìm tới bạn, có báo trước 20 giây.";
		t.add(Filterable.passThrough(Component.empty().append(dam("Cần biết\n\n", 0x7A1F1F)).append(chu(biet))));
		for (LoaiBoss l : LoaiBoss.values()) if (CauHinh.cua(l).bat()) for (Component c : trang(l)) t.add(Filterable.passThrough(c));
		ItemStack s = new ItemStack(Items.WRITTEN_BOOK);
		s.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Sổ Tay Săn Boss"), "Thợ Săn Già", 0, t, true));
		CustomData.update(DataComponents.CUSTOM_DATA, s, x -> {
			x.putBoolean(DAU, true);
			x.putString(MOI, "boss");
		});
		return s;
	}

	/** Người chơi thường không dùng lệnh /boss: vào lần đầu được phát sổ. */
	static void phatLanDau(ServerPlayer p) {
		if (!SoTran.phatSach.add(p.getUUID())) return;
		if (!p.getInventory().contains(SachBoss::laSach)) {
			PhanThuong.dua(p, sach());
			SoTran.daPhatSach(p.getUUID());
			p.sendSystemMessage(DqBoss.hien("Tặng bạn Sổ Tay Săn Boss: chuột phải để xem chỗ gọi, lễ vật và mẹo đánh.", ChatFormatting.GREEN), false);
		}
		SoTran.luu();
	}

	/** Món có custom_data {dq_sach:"boss"} (sổ cũ, hoặc món ghép từ công thức) bấm chuột phải thì thành sổ bản mới nhất rồi mở ra. */
	static InteractionResult moSo(Player ai, Level w, InteractionHand tay) {
		ItemStack s = ai.getItemInHand(tay);
		var d = s.get(DataComponents.CUSTOM_DATA);
		if (d == null || !d.copyTag().getStringOr(MOI, "").equals("boss") || !(ai instanceof ServerPlayer p)) return InteractionResult.PASS;
		ItemStack moi = sach();
		if (s.getCount() == 1) p.setItemInHand(tay, moi);
		else {
			s.shrink(1);
			PhanThuong.dua(p, moi);
		}
		p.inventoryMenu.broadcastChanges();
		p.openItemGui(moi, tay);
		return InteractionResult.SUCCESS;
	}

	private static boolean laSach(ItemStack s) {
		var d = s.get(DataComponents.CUSTOM_DATA);
		return d != null && d.copyTag().contains(DAU);
	}

	// ---------- Lệnh ----------
	/** Mỗi boss là một từ khoá riêng nên bấm Tab là có gợi ý. */
	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		var admin = Commands.<CommandSourceStack>hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS);
		var goi = Commands.literal("goi").requires(admin);
		var goc = Commands.literal("boss").executes(SachBoss::nhanSach);
		for (LoaiBoss l : LoaiBoss.values()) {
			goi.then(Commands.literal(l.ma).executes(c -> goi(c, l)));
			goc.then(Commands.literal(l.ma).executes(c -> {
				c.getSource().sendSuccess(() -> chiTiet(l), false);
				return 1;
			}));
		}
		d.register(goc.then(goi).then(Commands.literal("danhsach").executes(SachBoss::danhSach))
			.then(Commands.literal("dung").requires(admin).executes(c -> {
				int n = SoTran.dang.size();
				List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
				NghiThuc.quen();
				TuNhien.quen();
				c.getSource().sendSuccess(() -> Component.literal("Đã dừng " + n + " trận."), true);
				return 1;
			}))
			.then(Commands.literal("tailai").requires(admin).executes(c -> {
				CauHinh.doc();
				c.getSource().sendSuccess(() -> Component.literal("Đã đọc lại dq-boss.json."), true);
				return 1;
			})));
	}

	private static int nhanSach(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = c.getSource().getPlayerOrException();
		if (p.getInventory().contains(SachBoss::laSach)) {
			p.sendSystemMessage(DqBoss.hien("Sổ tay nằm trong túi bạn rồi, lật ra xem đi. Hoặc gõ /boss danhsach.", ChatFormatting.YELLOW), false);
			return 0;
		}
		if (p.getInventory().getFreeSlot() < 0) {
			p.sendSystemMessage(DqBoss.hien("Túi đầy quá, dọn một ô rồi gõ lại /boss nhé.", ChatFormatting.RED), false);
			return 0;
		}
		p.getInventory().add(sach());
		p.sendSystemMessage(DqBoss.hien("Đã đưa bạn Sổ Tay Săn Boss: chỗ gọi, lễ vật và mẹo đánh của 12 con.", ChatFormatting.GREEN), false);
		return 1;
	}

	private static MutableComponent chiTiet(LoaiBoss l) {
		return DqBoss.hien("", ChatFormatting.WHITE).append(Component.literal(l.ten).withStyle(x -> x.withColor(l.rgb).withBold(true)))
			.append(Component.literal("  " + sao(l) + "  " + (int) CauHinh.cua(l).mau() + " máu\n").withStyle(ChatFormatting.GRAY))
			.append(Component.literal("Nơi gọi: ").withStyle(ChatFormatting.YELLOW)).append(l.noi.moTa + "\n")
			.append(Component.literal("Nghi thức: ").withStyle(ChatFormatting.YELLOW)).append("đặt " + tenMon(Items.CRYING_OBSIDIAN) + ", ngồi, cầm " + tenMon(l.camTay) + " chuột phải hai lần; trong túi có " + mang(l) + "\n")
			.append(Component.literal("Mẹo: ").withStyle(ChatFormatting.YELLOW)).append(l.meo);
	}

	private static int danhSach(CommandContext<CommandSourceStack> c) {
		ServerPlayer p = c.getSource().getPlayer();
		MutableComponent m = DqBoss.hien("12 boss của máy chủ (rê chuột xem nhanh, bấm để xem kỹ):", ChatFormatting.GOLD);
		for (LoaiBoss l : LoaiBoss.values()) {
			if (!CauHinh.cua(l).bat()) continue;
			boolean da = p != null && SoTran.daHa(l, p.getUUID());
			m.append(Component.literal("\n" + (da ? "✔ " : "• ") + l.ten).withStyle(x -> x.withColor(l.rgb)
				.withHoverEvent(new HoverEvent.ShowText(chiTiet(l))).withClickEvent(new ClickEvent.RunCommand("/boss " + l.ma))))
				.append(Component.literal("  " + (int) CauHinh.cua(l).mau() + " máu, " + l.noi.moTa).withStyle(ChatFormatting.GRAY));
		}
		c.getSource().sendSuccess(() -> m, false);
		return 1;
	}

	/** Cho admin: gọi thẳng, bỏ qua lễ vật và nơi chốn. */
	private static int goi(CommandContext<CommandSourceStack> c, LoaiBoss l) {
		ServerLevel w = c.getSource().getLevel();
		if (w.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
			c.getSource().sendFailure(Component.literal("Thế giới đang ở chế độ Yên bình, boss không ra được."));
			return 0;
		}
		Vec3 cho = DiaDiem.quanh(w, l, c.getSource().getPosition(), 3, 8, 60);
		if (cho == null || DqBoss.goi(l, w, cho) == null) {
			c.getSource().sendFailure(Component.literal("Không có chỗ trống cho " + l.ten + " quanh đây."));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.literal("Đã gọi " + l.ten + "."), true);
		return 1;
	}
}
