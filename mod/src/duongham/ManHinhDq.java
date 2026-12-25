package duongham;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** Vẽ một màn server gửi: tiêu đề, danh sách khối cuộn được, hàng nút cố định ở đáy. Mọi số đo là điểm giao diện. */
final class ManHinhDq extends Screen {
	private static final int RONG = 300, DAU = 22, DONG = 10, NUT = 18, KHE = 3;
	/** Bấm xong mà chừng này tick server không vẽ lại thì đóng. */
	private static final int CHO_VE_LAI = 14;

	/** Một khối đã đo xong; y tính từ đầu phần cuộn, phai là mép phải của chữ và thanh tính từ mép trái khối. */
	private record Dat(DuLieu.Khoi k, int y, int cao, List<FormattedCharSequence> chu, int chuX, int chuY, int thanhY, int phai, ItemStack mon) {}

	private DuLieu.Man man;
	private final List<Dat> khoi = new ArrayList<>();
	private final Map<Button, Integer> nutCuon = new IdentityHashMap<>();
	private final List<Button> nutCoDinh = new ArrayList<>();
	private final List<Button> nutDay = new ArrayList<>();
	private int trai, tren, rong, cao, dinh, day, caoNoiDung, cuon, choDong;
	private boolean keo;
	private GuiEventListener nhinTruoc;

	ManHinhDq(DuLieu.Man man) {
		super(Component.literal(man.tieuDe()));
		this.man = man;
	}

	/** Server vẽ lại: cùng màn thì giữ chỗ đang cuộn. */
	void thay(DuLieu.Man moi) {
		if (!moi.ma().equals(man.ma())) cuon = 0;
		man = moi;
		choDong = 0;
		if (minecraft.gui.screen() == this) rebuildWidgets();
	}

	@Override
	protected void init() {
		khoi.clear();
		nutCuon.clear();
		nutCoDinh.clear();
		nutDay.clear();
		keo = false;
		rong = Math.min(RONG, width - 12);
		trai = (width - rong) / 2;

		List<List<DuLieu.Nut>> hangDay = xepHang(man.nut(), rong - 16);
		int caoDay = hangDay.isEmpty() ? 0 : hangDay.size() * (20 + KHE) - KHE + 10;

		int rongKhoi = rong - 18; // chừa lề và thanh cuộn
		List<Button> nut = new ArrayList<>();
		int y = 0;
		for (DuLieu.Khoi k : man.khoi()) y += do_(k, y, rongKhoi, nut) + 4;
		caoNoiDung = Math.max(0, y - 4);

		int caoNhin = Math.max(20, Math.min(caoNoiDung, height - 12 - DAU - caoDay - 8));
		cao = DAU + 4 + caoNhin + 4 + caoDay;
		tren = Math.max(0, (height - cao) / 2);
		dinh = tren + DAU + 4;
		day = dinh + caoNhin;

		// nút cố định thêm trước: chỗ nào chồng nhau thì chúng nhận chuột
		Button dong = Button.builder(Component.literal("×"), b -> onClose()).bounds(trai + rong - 19, tren + 4, 15, 15).build();
		nutCoDinh.add(addRenderableWidget(dong));
		int yDay = day + 4 + 6;
		for (List<DuLieu.Nut> hang : hangDay) {
			int tong = hang.stream().mapToInt(this::rongNut).sum() + KHE * (hang.size() - 1);
			int du = (rong - 16 - tong) / hang.size(), x = trai + 8;
			for (int i = 0; i < hang.size(); i++) {
				DuLieu.Nut n = hang.get(i);
				int w = i == hang.size() - 1 ? trai + rong - 8 - x : rongNut(n) + du;
				Button b = taoNut(n, x, yDay, w, 20);
				nutDay.add(b);
				nutCoDinh.add(addRenderableWidget(b));
				x += w + KHE;
			}
			yDay += 20 + KHE;
		}
		for (Button b : nut) addWidget(b);
		datCuon(cuon);
	}

	private int rongNut(DuLieu.Nut n) {
		return Math.max(40, font.width(n.chu()) + 12);
	}

	private List<List<DuLieu.Nut>> xepHang(List<DuLieu.Nut> ds, int toiDa) {
		List<List<DuLieu.Nut>> ra = new ArrayList<>();
		int dung = 0;
		for (DuLieu.Nut n : ds) {
			int w = Math.min(toiDa, rongNut(n));
			if (ra.isEmpty() || dung + KHE + w > toiDa) {
				ra.add(new ArrayList<>());
				dung = w;
			} else dung += KHE + w;
			ra.getLast().add(n);
		}
		return ra;
	}

	private Button taoNut(DuLieu.Nut n, int x, int y, int w, int h) {
		Button b = Button.builder(Component.literal(n.chu()), x0 -> bam(n.id())).bounds(x, y, w, h).build();
		b.active = !n.tat();
		return b;
	}

	/** Đo một khối, đặt nút của nó; trả chiều cao. Toạ độ x trong Dat tính từ mép trái khối. */
	private int do_(DuLieu.Khoi k, int y, int rongKhoi, List<Button> ra) {
		boolean the = k.loai().equals("the"), thanh = k.loai().equals("thanh");
		int le = the ? 6 : 3;
		ItemStack mon = monCua(k.mon());
		int cotTrai = !mon.isEmpty() ? 21 : k.loai().equals("muc") ? 9 : 0;
		int rongNut = k.nut().stream().mapToInt(this::rongNut).sum() + KHE * Math.max(0, k.nut().size() - 1);
		int chuX = le + (the ? 2 : 0) + cotTrai;
		// ít nút thì đặt bên phải cùng hàng, nhiều hoặc chật thì xuống dưới
		boolean canh = rongNut > 0 && rongNut <= rongKhoi * 45 / 100 && rongKhoi - chuX - le - rongNut - 6 >= 100;
		int phanTram = thanh ? font.width("100%") + 6 : 0;
		int rongChu = Math.max(30, rongKhoi - chuX - le - (canh ? rongNut + 6 : 0) - phanTram);
		List<FormattedCharSequence> chu = k.chu().isEmpty() ? List.of() : font.split(Component.literal(k.chu()), rongChu);
		int caoChu = chu.size() * DONG - (chu.isEmpty() ? 0 : 1);
		int caoThanh = thanh ? 9 : 0;
		int than = Math.max(caoChu + caoThanh, mon.isEmpty() ? 0 : 16);
		if (canh) than = Math.max(than, NUT);
		int chuY = le + Math.max(0, (than - caoChu - caoThanh) / 2);
		int caoKhoi = le * 2 + than;
		if (canh) {
			int x = trai + 8 + rongKhoi - le - rongNut;
			for (DuLieu.Nut n : k.nut()) {
				Button b = taoNut(n, x, 0, rongNut(n), NUT);
				nutCuon.put(b, y + (caoKhoi - NUT) / 2);
				ra.add(b);
				x += b.getWidth() + KHE;
			}
		} else if (!k.nut().isEmpty()) {
			int toiDa = rongKhoi - chuX - le;
			int yNut = caoKhoi - le + 3;
			for (List<DuLieu.Nut> hang : xepHang(k.nut(), toiDa)) {
				int x = trai + 8 + chuX;
				for (DuLieu.Nut n : hang) {
					Button b = taoNut(n, x, 0, Math.min(toiDa, rongNut(n)), NUT);
					nutCuon.put(b, y + yNut);
					ra.add(b);
					x += b.getWidth() + KHE;
				}
				yNut += NUT + KHE;
			}
			caoKhoi = yNut - KHE + le;
		}
		khoi.add(new Dat(k, y, caoKhoi, chu, chuX, chuY, chuY + caoChu + 3, rongKhoi - 3 - (canh ? rongNut + 6 : 0), mon));
		return caoKhoi;
	}

	private static ItemStack monCua(String id) {
		Identifier i = id == null ? null : Identifier.tryParse(id);
		return i == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(i).map(ItemStack::new).orElse(ItemStack.EMPTY);
	}

	private void datCuon(int moi) {
		cuon = Math.max(0, Math.min(moi, caoNoiDung - (day - dinh)));
		nutCuon.forEach((b, y) -> b.setY(dinh + y - cuon));
	}

	private void bam(String id) {
		Goi.bam(man.ma(), id);
		// khoá nút tới khi server vẽ lại; không vẽ lại thì tick() đóng màn
		nutCuon.keySet().forEach(b -> b.active = false);
		nutDay.forEach(b -> b.active = false);
		choDong = CHO_VE_LAI;
	}

	@Override
	public void tick() {
		if (choDong > 0 && --choDong == 0) onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		extractTransparentBackground(g);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		if (getFocused() != nhinTruoc) { // chuyển nút bằng phím Tab thì cuộn theo
			nhinTruoc = getFocused();
			Integer y = nhinTruoc instanceof Button b ? nutCuon.get(b) : null;
			if (y != null && (y < cuon || y + NUT > cuon + day - dinh)) datCuon(y - 4);
		}
		g.fill(trai, tren, trai + rong, tren + cao, 0xF2121319);
		g.fill(trai, tren, trai + rong, tren + DAU, 0xFF23252F);
		g.outline(trai - 1, tren - 1, rong + 2, cao + 2, 0xFF000000);
		g.outline(trai, tren, rong, cao, 0xFF6B7080);
		g.fill(trai + 1, tren + DAU, trai + rong - 1, tren + DAU + 1, 0xFFC8961E);
		g.centeredText(font, title(), trai + rong / 2, tren + 7, 0xFFFFC52E);
		if (!man.nut().isEmpty()) g.fill(trai + 8, day + 4, trai + rong - 8, day + 5, 0xFF3A3E4C);

		g.enableScissor(trai + 1, dinh, trai + rong - 1, day);
		for (Dat d : khoi) ve(g, d);
		for (Button b : nutCuon.keySet()) b.extractRenderState(g);
		g.disableScissor();

		int nhin = day - dinh;
		if (caoNoiDung > nhin) {
			int x = trai + rong - 7, dai = Math.max(12, nhin * nhin / caoNoiDung);
			int y = dinh + (nhin - dai) * cuon / (caoNoiDung - nhin);
			g.fill(x, dinh, x + 3, day, 0xFF23252F);
			g.fill(x, y, x + 3, y + dai, keo ? 0xFFFFFFFF : 0xFF9298AA);
		}
		super.extractRenderState(g);
	}

	/** Tiêu đề của màn đang hiện (server có thể đổi khi vẽ lại). */
	private Component title() {
		return Component.literal(font.plainSubstrByWidth(man.tieuDe(), rong - 44));
	}

	private void ve(GuiGraphicsExtractor g, Dat d) {
		int x = trai + 8, y = dinh + d.y - cuon, w = rong - 18;
		if (y >= day || y + d.cao <= dinh) return;
		DuLieu.Khoi k = d.k;
		boolean the = k.loai().equals("the");
		if (the) {
			g.fill(x, y, x + w, y + d.cao, 0xFF262936);
			g.outline(x, y, w, d.cao, 0xFF434859);
			g.fill(x, y, x + 3, y + d.cao, k.mau());
		}
		if (!d.mon.isEmpty()) g.fakeItem(d.mon, x + d.chuX - 20, y + (the ? 6 : 3) + (d.chu.size() > 1 ? 0 : Math.max(0, d.chuY - (the ? 6 : 3) - 4)));
		else if (k.loai().equals("muc")) g.fill(x + d.chuX - 7, y + d.chuY + 3, x + d.chuX - 4, y + d.chuY + 6, k.mau() == 0xFFFFFFFF ? 0xFFC8961E : k.mau());
		boolean thanh = k.loai().equals("thanh");
		int mauChu = thanh ? 0xFFFFFFFF : k.mau();
		for (int i = 0; i < d.chu.size(); i++) g.text(font, d.chu.get(i), x + d.chuX, y + d.chuY + i * DONG, mauChu);
		if (!thanh) return;
		String pt = Math.round(k.tyLe() * 100) + "%";
		int mau = k.mau() == 0xFFFFFFFF ? 0xFF55CC55 : k.mau();
		int phai = x + d.phai;
		g.text(font, pt, phai - font.width(pt), y + d.chuY, mau);
		int bx = x + d.chuX, by = y + d.thanhY, bw = phai - bx, day_ = (int) Math.round((bw - 2) * k.tyLe());
		g.fill(bx, by, bx + bw, by + 6, 0xFF050507);
		g.fill(bx + 1, by + 1, bx + bw - 1, by + 5, 0xFF2E313D);
		g.fill(bx + 1, by + 1, bx + 1 + day_, by + 5, mau);
		g.fill(bx + 1, by + 1, bx + 1 + day_, by + 2, 0x60FFFFFF);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean lienTiep) {
		if (caoNoiDung > day - dinh && e.isLeftMouse() && e.x() >= trai + rong - 9 && e.x() < trai + rong - 2 && e.y() >= dinh && e.y() < day) {
			keo = true;
			return true;
		}
		if (e.y() >= dinh && e.y() < day) return super.mouseClicked(e, lienTiep);
		// ngoài vùng cuộn: nút đã cuộn khuất không được ăn chuột
		for (Button b : nutCoDinh) if (b.mouseClicked(e, lienTiep)) return true;
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (!keo) return super.mouseDragged(e, dx, dy);
		int nhin = day - dinh, dai = Math.max(12, nhin * nhin / caoNoiDung);
		datCuon((int) Math.round((e.y() - dinh - dai / 2.0) * (caoNoiDung - nhin) / Math.max(1, nhin - dai)));
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		keo = false;
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double ngang, double doc) {
		datCuon(cuon - (int) Math.round(doc * 20));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (Phim.VIEC.matches(e)) {
			if (!e.repeat()) onClose(); // giữ phím lâu thì hệ điều hành gửi lặp: không coi là bấm thêm
			return true;
		}
		return super.keyPressed(e);
	}

	/** Cho bài tự kiểm: mọi nút và khung nằm gọn trong màn hình. */
	boolean gonTrongManHinh() {
		if (trai < 0 || tren < 0 || trai + rong > width || tren + cao > height) return false;
		for (Button b : nutCoDinh) if (b.getX() < trai || b.getRight() > trai + rong || b.getBottom() > tren + cao) return false;
		for (Button b : nutCuon.keySet()) if (b.getX() < trai || b.getRight() > trai + rong) return false;
		return true;
	}

	int soKhoi() {
		return khoi.size();
	}

	String ma() {
		return man.ma();
	}
}
