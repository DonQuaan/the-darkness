package duongham;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/**
 * Bộ tự kiểm, chỉ chạy khi mở game với -Dduongham.tukiem=true (máy thử). Kết quả ở log, dòng [Thu].
 * Chạy một lần sau khi vào thế giới; F7 đổi cỡ giao diện để chụp ảnh.
 */
final class TuKiem {
	private static final boolean BAT = Boolean.getBoolean("duongham.tukiem");
	private static int tick, dat, hong;
	private static boolean f7;

	private TuKiem() {}

	static void tick(Minecraft mc) {
		if (!BAT) return;
		boolean nhan = InputConstants.isKeyDown(InputConstants.getKey("key.keyboard.f7").getValue());
		if (nhan && !f7) {
			int co = mc.options.guiScale().get() % 4 + 1;
			mc.options.guiScale().set(co);
			mc.resizeGui();
			mc.player.sendOverlayMessage(Component.literal("co giao dien " + co));
		}
		f7 = nhan;
		if (mc.gui.overlay() != null || ++tick != 60) return;
		try {
			phim(mc);
			mayCham();
			duLieu();
			manHinh(mc);
			coGiMoi(mc);
			giuPhim(mc);
		} catch (RuntimeException e) {
			e.printStackTrace();
			kiem(false, "nem loi: " + e);
		}
		System.out.println("[Thu] duongham: " + dat + " dat, " + hong + " hong");
	}

	private static void kiem(boolean dung, String ten) {
		if (dung) dat++;
		else hong++;
		System.out.println("[Thu] " + (dung ? "DAT  " : "HONG ") + ten);
	}

	/**
	 * Chỉ chạy trong một màn hoặc khi ngồi thuyền: cùng phím mà không đụng nhau. JourneyMap phải kể từng phím (Context.GUI):
	 * fullscreen_waypoints tên giống nhưng chạy ngay trong thế giới.
	 */
	private static final String NGU_CANH = "key\\.journeymap\\.(fullscreen_create_waypoint|fullscreen_chat_position|fullscreen_options|fullscreen_follow_player|fullscreen\\..*)"
			+ "|key\\.iteminteractions\\..*|key\\.inventoryessentials\\..*|key\\.shippy-ships\\..*|key\\.repeatRecipeOrTrade";

	private static void phim(Minecraft mc) {
		InputConstants.Key g = Phim.VIEC.getDefaultKey();
		List<String> giuG = new ArrayList<>();
		Map<String, List<String>> theoPhim = new HashMap<>();
		for (KeyMapping m : mc.options.keyMappings) {
			if (m.getCategory() == KeyMapping.Category.DEBUG) continue;
			InputConstants.Key k = KeyMappingHelper.getBoundKeyOf(m);
			System.out.println("[Thu] phim " + m.getName() + " = " + m.saveString() + (m.isDefault() ? "" : " (mac dinh " + m.getDefaultKey().getName() + ")"));
			if (m != Phim.VIEC && k.equals(g)) giuG.add(m.getName());
			if (!m.isUnbound()) theoPhim.computeIfAbsent(k.getName(), x -> new ArrayList<>()).add(m.getName());
		}
		theoPhim.forEach((k, ds) -> {
			if (ds.size() > 1) System.out.println("[Thu] trung " + k + " " + ds);
		});
		for (String ten : DonPhim.GO) if (KeyMapping.get(ten) == null) System.out.println("[Thu] khong co phim " + ten);
		if (!DonPhim.vuaDon) {
			System.out.println("[Thu] da don tu truoc: khong dung vao phim, quickActions = " + mc.options.keyQuickActions.saveString());
			return;
		}
		for (String phim : new String[] {"b", "c", "h", "i", "j", "k", "n", "r", "v", "period"}) {
			List<String> ds = theoPhim.getOrDefault("key.keyboard." + phim, List.of()).stream().filter(t -> !t.matches(NGU_CANH)).toList();
			kiem(ds.size() <= 1, "phim " + phim + " mot viec " + ds);
		}
		kiem(giuG.isEmpty(), "khong phim nao khac giu G " + giuG);
		kiem(mc.options.keyQuickActions.isUnbound(), "quickActions da go khoi G");
		KeyMapping chieu = KeyMapping.get("key.uselessreptile.primaryAbilityKey");
		kiem(chieu == null || !chieu.isUnbound() && theoPhim.get(KeyMappingHelper.getBoundKeyOf(chieu).getName()).size() == 1,
				"chieu khi cuoi co phim rieng: " + (chieu == null ? "khong co mod" : chieu.saveString()));
		// bảng Y của đũa không có nút ghim, huỷ chọn, bảng màu: ba phím này phải còn và không trùng ai
		for (String ten : new String[] {"key.wands.pin", "key.wands.clear_wand", "key.wands.palette_menu"}) {
			KeyMapping m = KeyMapping.get(ten);
			kiem(m == null || !m.isUnbound() && theoPhim.get(KeyMappingHelper.getBoundKeyOf(m).getName()).size() == 1,
					"dua van con phim " + ten + ": " + (m == null ? "khong co mod" : m.saveString() + " " + theoPhim.get(KeyMappingHelper.getBoundKeyOf(m).getName())));
		}
		KeyMapping bang = KeyMapping.get("key.journeymap.fullscreen_waypoints");
		kiem(bang == null || !bang.saveString().equals("key.keyboard.n"), "N khong mo bang diem danh dau: " + (bang == null ? "khong co mod" : bang.saveString()));
		kiem(!CauHinh.chuaDonPhim(), "da danh dau phimDaDon");
	}

	/** "Có gì mới" server chỉ gửi một lần: đang ở màn khác bao lâu cũng phải còn (choLuc = 0 là đã chờ quá hạn). */
	private static void coGiMoi(Minecraft mc) {
		String moi = "{\"v\":1,\"ma\":\"comoi\",\"tieuDe\":\"Có gì mới\"}";
		Screen khac = new ChatScreen("", false);
		mc.gui.setScreen(khac);
		Goi.nhan(mc, moi);
		Goi.choLuc = 0;
		mc.gui.setScreen(null);
		Goi.tick(mc);
		kiem(dangHien(mc, "comoi"), "co gi moi cho qua 30 giay van hien");
		mc.gui.setScreen(khac);
		Goi.nhan(mc, XAU);
		Goi.choLuc = 0;
		mc.gui.setScreen(null);
		Goi.tick(mc);
		kiem(mc.gui.screen() == null, "man thuong cho qua 30 giay thi bo");
		mc.gui.setScreen(khac);
		Goi.nhan(mc, moi);
		Goi.nhan(mc, XAU);
		mc.gui.setScreen(null);
		Goi.tick(mc);
		boolean hoiTruoc = dangHien(mc, "xau");
		mc.gui.setScreen(null);
		Goi.tick(mc);
		kiem(hoiTruoc && dangHien(mc, "comoi"), "man toi sau khong de mat co gi moi");
		mc.gui.setScreen(null);
	}

	private static boolean dangHien(Minecraft mc, String ma) {
		return mc.gui.screen() instanceof ManHinhDq m && m.ma().equals(ma);
	}

	/** Giữ G: đưa đúng chuỗi sự kiện nhấn, lặp (-1), nhả (0) vào KeyboardHandler như SDL gửi. */
	private static void giuPhim(Minecraft mc) {
		InputConstants.Key g = Phim.VIEC.getDefaultKey();
		KeyEvent nhan = new KeyEvent(g.getValue(), 'g', 0, false), lap = new KeyEvent(g.getValue(), 'g', 0, true);
		long cua = mc.getWindow().handle();
		mc.gui.setScreen(null);
		demBam();
		mc.keyboardHandler.keyPress(cua, 1, nhan);
		for (int i = 0; i < 5; i++) mc.keyboardHandler.keyPress(cua, -1, lap);
		int lan = demBam();
		kiem(lan == 1, "giu G trong the gioi chi la mot lan bam: " + lan);
		mc.keyboardHandler.keyPress(cua, 0, nhan);

		Goi.nhan(mc, "{\"v\":1,\"ma\":\"viec\"}");
		Screen man = mc.gui.screen();
		mc.keyboardHandler.keyPress(cua, -1, lap);
		kiem(man instanceof ManHinhDq && mc.gui.screen() == man, "G lap khong dong man");
		mc.gui.setScreen(man);
		mc.keyboardHandler.keyPress(cua, 1, nhan);
		kiem(mc.gui.screen() == null, "bam G lan nua thi dong man");
		for (int i = 0; i < 5; i++) mc.keyboardHandler.keyPress(cua, -1, lap);
		lan = demBam();
		kiem(lan == 0 && mc.gui.screen() == null, "giu tiep sau khi dong khong hoi lai server: " + lan);
		mc.keyboardHandler.keyPress(cua, 0, nhan);
	}

	private static int demBam() {
		int n = 0;
		while (Phim.VIEC.consumeClick()) n++;
		return n;
	}

	private static void mayCham() {
		int[] f = new int[MayCham.SO_MAU];
		java.util.Arrays.fill(f, 60);
		java.util.Arrays.fill(f, 0, 25, 5);
		kiem(MayCham.cau(f, true, 8) == null, "may cham: 25 giay khung lan trong 60 giay thi khong nhac");
		java.util.Arrays.fill(f, MayCham.CHAM);
		kiem(MayCham.cau(f, false, 8) == null, "may cham: dung 30 thi khong nhac");
		java.util.Arrays.fill(f, 22);
		String sh = MayCham.cau(f, true, 8), xa = MayCham.cau(f, false, 8), gan = MayCham.cau(f, false, 6);
		kiem(sh.contains("22") && sh.contains("Bấm K") && !sh.contains("Render"), "may cham: dang bat shader thi chi noi phim K: " + sh);
		kiem(xa.contains("Render Distance để 6") && xa.contains("Minimal") && !xa.contains("shader"), "may cham: khong shader thi noi hai cho chinh: " + xa);
		kiem(!gan.contains("Render") && gan.contains("Minimal"), "may cham: tam nhin da 6 thi khong bao giam nua: " + gan);
	}

	private static void duLieu() {
		for (String xau : new String[] {"", "abc", "[]", "{}", "{\"ma\":5}", "{\"ma\":\"x\"", "null", "[".repeat(30000)}) {
			kiem(DuLieu.doc(xau) == null, "du lieu hong tra null: " + xau.substring(0, Math.min(20, xau.length())));
		}
		DuLieu.Man m = DuLieu.doc("{\"v\":1,\"ma\":\"x\",\"khoi\":5,\"nut\":\"a\"}");
		kiem(m != null && m.khoi().isEmpty() && m.nut().isEmpty(), "truong sai kieu thi bo");
		m = DuLieu.doc(XAU);
		kiem(m != null && m.khoi().size() == 4, "khoi la va khoi khong phai doi tuong bi bo: " + (m == null ? -1 : m.khoi().size()));
		kiem(m != null && m.khoi().get(0).tyLe() == 0 && m.khoi().get(1).tyLe() == 1, "tyLe sai thi 0, qua 1 thi 1");
		kiem(m != null && m.nut().size() == 1 && !m.nut().get(0).tat(), "nut thieu id bi bo, tat sai kieu la false");
		kiem(m != null && m.khoi().get(3).chu().length() == 2000 && m.khoi().get(0).mau() == 0xFFFFFFFF, "chu qua dai bi cat, mau la thanh trang");
	}

	private static final String XAU = "{\"v\":9,\"ma\":\"xau\",\"tieuDe\":\"Dữ liệu lạ: " + "rất dài ".repeat(30) + "\",\"khoi\":["
			+ "{\"loai\":\"thanh\",\"tyLe\":\"abc\",\"mau\":\"cau vong\",\"mon\":\"!!!\"},"
			+ "{\"loai\":\"thanh\",\"chu\":\"Quá đầy\",\"tyLe\":7,\"mon\":\"khong:co\"},"
			+ "{\"loai\":\"bieudo\",\"chu\":\"loại chưa biết\"},3,null,\"chu\",{\"chu\":\"thiếu loại\"},"
			+ "{\"loai\":\"the\",\"chu\":\"Thẻ nhiều nút\",\"nut\":[" + "{\"id\":\"a\",\"chu\":\"Một nút có chữ rất là dài dòng văn tự\"},".repeat(8) + "{}]},"
			+ "{\"loai\":\"dong\",\"chu\":\"" + "Khôngcódấucáchnàotrongcảdòngnày".repeat(100) + "\",\"mon\":\"minecraft:air\"}],"
			+ "\"nut\":[{\"id\":\"ok\",\"chu\":\"Được\",\"tat\":\"co\"},{\"chu\":\"không id\"}]}";

	/** Dựng màn dữ liệu lạ ở mọi cỡ giao diện: không văng, không tràn ra ngoài. */
	private static void manHinh(Minecraft mc) {
		int cu = mc.options.guiScale().get();
		DuLieu.Man m = DuLieu.doc(XAU);
		for (int co = 1; co <= 4; co++) {
			mc.options.guiScale().set(co);
			mc.resizeGui();
			ManHinhDq man = new ManHinhDq(m);
			mc.gui.setScreen(man);
			kiem(man.gonTrongManHinh() && man.soKhoi() == 4, "man du lieu la nam gon, co " + co + " (" + man.width + "x" + man.height + ")");
			man.mouseScrolled(0, 0, 0, -999);
			man.mouseScrolled(0, 0, 0, 999);
			mc.gui.setScreen(null);
		}
		mc.options.guiScale().set(cu);
		mc.resizeGui();
		Goi.nhan(mc, "{hỏng");
		kiem(mc.gui.screen() == null, "goi hong khong mo man nao");
		Screen khac = new ChatScreen("", false);
		mc.gui.setScreen(khac);
		Goi.nhan(mc, XAU);
		boolean khongChen = mc.gui.screen() == khac;
		mc.gui.setScreen(null);
		Goi.tick(mc);
		kiem(khongChen && mc.gui.screen() instanceof ManHinhDq, "dang mo man khac thi khong chen, dong roi moi hien");
		mc.gui.setScreen(null);
	}
}
