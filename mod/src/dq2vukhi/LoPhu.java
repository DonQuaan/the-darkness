package dq2vukhi;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.So2;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.Ngay;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntFunction;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import org.jspecify.annotations.Nullable;

/**
 * Hai trang phụ của Lò Rèn (công tắc "bac").
 * Phân giải: trả lại một phần nguyên liệu đã bỏ vào món, không bao giờ hơn.
 * Sổ lò: custom_data.dq2.lo = {nguoi, ngay, quai, boss, nang}. Số đếm gom trong bộ nhớ, ghi vào món mỗi 30 giây hoặc khi cất món,
 * để món không bị dựng lại sau mỗi nhát đánh.
 */
public final class LoPhu implements Goi2 {
	/** CAY: rèn dần từ bậc II; DO_NGHE: rèn thẳng ở lò với 0,6 giá bậc; DOC_BAN: nhặt được, không rèn. */
	public enum Loai { CAY, DO_NGHE, DOC_BAN }

	/** Số đếm của một món. */
	public record Dem(long quai, long boss, double nang) {
		public static final Dem RONG = new Dem(0, 0, 0);

		public Dem gop(Dem o) {
			return new Dem(quai + o.quai, boss + o.boss, Math.max(nang, o.nang));
		}
	}

	/** Lần bấm phân giải thứ nhất đang chờ lần thứ hai. */
	public record Hoi(String dau, int luc) {}

	private record Cam(ItemStack mon, String seri) {}

	public static final int HAN_BAM = 200;
	/** Dấu nhận ra dòng mô tả do sổ lò viết. */
	private static final String DAU_DONG = "dq2:lo";
	private static final long[] MOC = {100, 1_000, 10_000};

	private static final Map<UUID, Map<String, Dem>> CHO = new HashMap<>();
	private static final Map<UUID, Cam> CAM = new HashMap<>();
	private static final Map<UUID, Hoi> HOI = new HashMap<>();

	@Override
	public void dangKy() {
		So2.trang("phan_giai", "Lò Rèn", "Phân giải", "minecraft:grindstone", () -> Bat.co("bac"), LoPhu::vePhanGiai, LoPhu::bamPhanGiai);
		So2.trang("so_lo", "Lò Rèn", "Sổ lò của món", "minecraft:writable_book", () -> Bat.co("bac"), LoPhu::veSo, (p, n) -> {});
		Nhip2.moiNguoi(10, LoPhu::ngo);
		// cất món phải thấy ngay lúc rương còn mở và món vứt còn ở sát người; chỉ so đối tượng nên rẻ
		Nhip2.moiNguoi(1, p -> {
			if (Bat.co("bac")) dangCam(p);
		});
		Nhip2.moiNguoi(600, LoPhu::ghiHet);
		Nhip2.HA_QUAI.add((p, e, nguon) -> {
			if (nguon.getEntity() == p && laQuai(e)) dem(p, new Dem(1, 0, 0), nguon.getWeaponItem());
		});
		Nhip2.BOSS_HA.add((s, ma, duCong, lanDau, trongRaid) -> {
			for (UUID id : duCong) {
				ServerPlayer p = s.getPlayerList().getPlayer(id);
				if (p != null) dem(p, new Dem(0, 1, 0), null);
			}
		});
		// gồm cả đòn của chiêu (GayDon), thứ mà Nhip2.DANH_TRUNG không gọi; chạy trong lúc tính sát thương nên tự bắt lỗi
		LopDon.nghe((d, st) -> {
			try {
				if (st > 0 && d.nguon().getEntity() == d.nguoi() && laQuai(d.doi())) dem(d.nguoi(), new Dem(0, 0, st), d.nguon().getWeaponItem());
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] so lo: khong ghi duoc don", e);
			}
		});
		Nhip2.RA.add(p -> {
			try {
				ghiHet(p);
			} finally {
				UUID id = p.getUUID();
				CHO.remove(id);
				CAM.remove(id);
				HOI.remove(id);
			}
		});
		// trước khi đồ rơi ra lúc chết; luôn cho chết như thường
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, nguon, st) -> {
			if (e instanceof ServerPlayer p) an(() -> ghiHet(p));
			return true;
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> an(() -> s.getPlayerList().getPlayers().forEach(LoPhu::ghiHet)));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			CHO.clear();
			CAM.clear();
			HOI.clear();
		});
	}

	private static void an(Runnable r) {
		try {
			r.run();
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] so lo: khong ghi duoc vao mon", e);
		}
	}

	// ---------- phần tính, thử được ngoài game ----------

	/** Cách món này đến tay người chơi, đọc từ "loai" và "nguon". Có nguồn nhặt được thì tính là nhặt, mức trả thấp nhất. */
	public static Loai loai(JsonObject mon) {
		JsonObject nguon = mon.has("nguon") && mon.get("nguon").isJsonObject() ? mon.getAsJsonObject("nguon") : new JsonObject();
		if (nguon.size() != 1 || !nguon.has("lo_ren")) return Loai.DOC_BAN;
		// cây bậc cao mà không có món trước thì lò rèn thẳng với giá đồ nghề, không được trả theo cả cây
		boolean leoCay = Json2.chu(mon, "loai", "").equals("cay") && (!Json2.chu(nguon, "lo_ren", "").isEmpty() || Json2.nguyen(mon, "bac", 0) <= 1);
		return leoCay ? Loai.CAY : Loai.DO_NGHE;
	}

	/** Giá lên bậc này trong dq2/bac; chưa điền thì rỗng. */
	public static Map<String, Long> gia(int bac) {
		Map<String, Long> ra = new LinkedHashMap<>();
		JsonObject o = Kho2.mot("bac", String.format(Locale.ROOT, "b%02d", bac));
		if (o != null && o.has("gia") && o.get("gia").isJsonObject()) o.getAsJsonObject("gia").entrySet().forEach(e -> ra.put(e.getKey(), e.getValue().getAsLong()));
		return ra;
	}

	/**
	 * Nguyên liệu trả lại khi phân giải, luôn làm tròn xuống.
	 * CAY: 60 % tổng giá từ bậc II tới bậc món (bậc I phát miễn phí nên không trả gì).
	 * DO_NGHE: đã bỏ vào 60 % giá bậc, trả 60 % của phần ấy. DOC_BAN: 30 % giá đúng bậc.
	 * Vật chứng không bao giờ bị tiêu nên không trả.
	 */
	public static Map<String, Long> hoan(Loai loai, int bac, IntFunction<Map<String, Long>> gia) {
		Map<String, Long> tong = new LinkedHashMap<>();
		for (int i = loai == Loai.CAY ? 2 : Math.max(1, bac); i <= Math.min(12, bac); i++) gia.apply(i).forEach((ma, so) -> tong.merge(ma, Math.max(0, so), Long::sum));
		tong.remove("vat_chung");
		tong.replaceAll((ma, so) -> switch (loai) {
			case CAY -> so * 6 / 10;
			case DO_NGHE -> so * 6 / 10 * 6 / 10;
			case DOC_BAN -> so * 3 / 10;
		});
		tong.values().removeIf(so -> so <= 0);
		return tong;
	}

	/**
	 * Lò phát món bậc I không lấy gì một lần mỗi vai, sau đó phải trả giá. Phân giải món cây thì mở lại lượt không lấy gì: người ấy tự bỏ món chứ không làm mất.
	 * Mỗi lượt mở lại đổi bằng một món cây vừa mất, và bậc I phân giải trả 0, nên không sinh thêm gì. Rỗng khi không phải món của cây.
	 */
	public static String khoaPhatLai(Loai loai, String ma) {
		String vai = LoRen.vaiCay(ma);
		return loai != Loai.CAY || vai.isEmpty() ? "" : "bac.phat." + vai;
	}

	public static boolean conHan(@Nullable Hoi h, String dau, int nay) {
		return h != null && h.dau.equals(dau) && nay >= h.luc && nay - h.luc <= HAN_BAM;
	}

	/** Số mốc đã qua: 0 tới 3. */
	public static int moc(long quai) {
		int n = 0;
		while (n < MOC.length && quai >= MOC[n]) n++;
		return n;
	}

	public static String so(long n) {
		return String.format(Locale.GERMANY, "%,d", n);
	}

	/** Dòng mô tả trên món, null khi chưa qua mốc nào. */
	public static @Nullable String dongMoc(long quai, String nguoi) {
		int n = moc(quai);
		if (n == 0) return null;
		String cuoi = "đã qua mốc " + so(MOC[n - 1]) + " quái";
		return nguoi.isEmpty() ? "Sổ lò: " + cuoi : "Lò rèn của " + nguoi + ", " + cuoi;
	}

	public static Dem doc(CompoundTag dq2) {
		CompoundTag lo = dq2.getCompoundOrEmpty("lo");
		return new Dem(lo.getLongOr("quai", 0), lo.getLongOr("boss", 0), lo.getDoubleOr("nang", 0));
	}

	// ---------- ghi vào món ----------

	private static void suaDau(ItemStack s, java.util.function.Consumer<CompoundTag> sua) {
		CustomData.update(DataComponents.CUSTOM_DATA, s, tat -> {
			CompoundTag dq2 = tat.getCompoundOrEmpty("dq2");
			sua.accept(dq2);
			tat.put("dq2", dq2);
		});
	}

	/** Ghi người rèn và ngày rèn, chỉ lần đầu. Nơi nào dựng món mới ở lò thì gọi ngay sau khi dựng. */
	public static void ghiRen(ItemStack s, ServerPlayer p) {
		ghiRen(s, p.getGameProfile().name(), Ngay.homNay(p.level().getServer()));
	}

	public static void ghiRen(ItemStack s, String nguoi, long ngay) {
		CompoundTag dau = Mon2.dau(s);
		if (dau == null || dau.getCompoundOrEmpty("lo").contains("nguoi")) return;
		suaDau(s, dq2 -> {
			CompoundTag lo = dq2.getCompoundOrEmpty("lo");
			lo.putString("nguoi", nguoi);
			lo.putLong("ngay", ngay);
			dq2.put("lo", lo);
		});
	}

	/** Cộng số đếm vào sổ của món rồi sửa dòng mốc nếu cần. */
	public static void ghi(ItemStack s, Dem them) {
		if (Mon2.dau(s) == null) return;
		suaDau(s, dq2 -> {
			Dem moi = doc(dq2).gop(them);
			CompoundTag lo = dq2.getCompoundOrEmpty("lo");
			lo.putLong("quai", moi.quai);
			lo.putLong("boss", moi.boss);
			lo.putDouble("nang", moi.nang);
			dq2.put("lo", lo);
		});
		veDong(s);
	}

	/** Đặt lại dòng mốc (món vừa nâng bậc được dựng mô tả mới nên mất dòng). Đúng rồi thì không đụng món. */
	public static void veDong(ItemStack s) {
		CompoundTag dau = Mon2.dau(s);
		if (dau == null) return;
		String chu = dongMoc(doc(dau).quai, dau.getCompoundOrEmpty("lo").getStringOr("nguoi", ""));
		if (chu == null) return;
		JsonObject mon = duLieuCam(s);
		// món nhặt được không ai rèn: dòng mốc không gắn tên người
		if (mon != null && loai(mon) == Loai.DOC_BAN) chu = dongMoc(doc(dau).quai, "");
		List<Component> dong = new ArrayList<>(s.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
		Component moi = Component.literal(chu).withStyle(x -> x.withColor(ChatFormatting.GOLD).withItalic(false).withInsertion(DAU_DONG));
		int i = 0;
		while (i < dong.size() && !DAU_DONG.equals(dong.get(i).getStyle().getInsertion())) i++;
		if (i < dong.size()) {
			if (dong.get(i).getString().equals(chu)) return;
			dong.set(i, moi);
		} else if (dong.size() < ItemLore.MAX_LINES) dong.add(moi);
		else return;
		s.set(DataComponents.LORE, new ItemLore(dong));
	}

	// ---------- đếm trong bộ nhớ ----------

	private static boolean laQuai(Entity e) {
		return e instanceof Enemy || !Noi.quai.ma(e).isEmpty();
	}

	/** Số seri của món, rỗng khi không phải món có bậc. Nâng bậc giữ nguyên seri nên số đang chờ không lạc. */
	private static String seri(ItemStack s) {
		CompoundTag dau = Mon2.dau(s);
		if (dau == null) return "";
		return dau.contains("sr") ? String.valueOf(dau.get("sr")) : "m:" + dau.getStringOr("m", "");
	}

	/** Món đang cầm; cất món cũ thì ghi số của nó ngay. Nhớ theo chính món đó nên đường đánh không phải đọc lại dấu. */
	private static String dangCam(ServerPlayer p) {
		ItemStack s = p.getMainHandItem();
		Cam cu = CAM.get(p.getUUID());
		// món vừa bị vứt hay chuyển đi có thể để lại đúng đối tượng cũ với số lượng 0: khi ấy phải đọc lại
		if (cu != null && cu.mon == s && (!s.isEmpty() || cu.seri.isEmpty())) return cu.seri;
		String seri = seri(s);
		CAM.put(p.getUUID(), new Cam(s, seri));
		if (cu != null && !cu.seri.isEmpty() && !cu.seri.equals(seri)) ghiMon(p, cu.seri);
		return seri;
	}

	/** vuKhi: món mà nguồn sát thương mang theo (tên, đinh ba giữ món đã bắn, ném ra nó), nên đổi tay giữa đường bay không tính nhầm. */
	private static void dem(ServerPlayer p, Dem them, @Nullable ItemStack vuKhi) {
		if (!Bat.co("bac")) return;
		String seri = vuKhi == null || vuKhi == p.getMainHandItem() ? dangCam(p) : seri(vuKhi);
		if (!seri.isEmpty()) CHO.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).merge(seri, them, Dem::gop);
	}

	private static void ngo(ServerPlayer p) {
		if (!Bat.co("bac") || dangCam(p).isEmpty()) return;
		ItemStack s = p.getMainHandItem();
		CompoundTag dau = Mon2.dau(s);
		if (dau == null) return;
		String chu = dau.getStringOr("chu", "");
		if (chu.isEmpty() || chu.equals(p.getUUID().toString())) ghiRen(s, p);
		veDong(s);
	}

	/** Tìm món theo seri trong túi, trong rương đang mở, trên con trỏ và dưới đất quanh người; không thấy thì giữ số lại chờ lần cầm sau. */
	private static void ghiMon(ServerPlayer p, String seri) {
		Map<String, Dem> cho = CHO.get(p.getUUID());
		if (cho == null || !cho.containsKey(seri)) return;
		var tui = p.getInventory();
		for (int i = 0; i < tui.getContainerSize(); i++) {
			if (seri(tui.getItem(i)).equals(seri)) {
				ghi(tui.getItem(i), cho.remove(seri));
				return;
			}
		}
		for (Slot o : p.containerMenu.slots) {
			if (seri(o.getItem()).equals(seri)) {
				ghi(o.getItem(), cho.remove(seri));
				o.setChanged();
				return;
			}
		}
		ItemStack treo = p.containerMenu.getCarried();
		if (seri(treo).equals(seri)) {
			ghi(treo, cho.remove(seri));
			return;
		}
		// vừa vứt xuống để trao cho bạn: người nhặt phải đọc được đủ số
		var roi = p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(8), x -> seri(x.getItem()).equals(seri));
		if (!roi.isEmpty()) ghi(roi.getFirst().getItem(), cho.remove(seri));
	}

	private static void ghiHet(ServerPlayer p) {
		Map<String, Dem> cho = CHO.get(p.getUUID());
		if (cho == null) return;
		for (String seri : List.copyOf(cho.keySet())) ghiMon(p, seri);
	}

	// ---------- trang ----------

	private static String tenBac(int bac) {
		JsonObject o = Kho2.mot("bac", String.format(Locale.ROOT, "b%02d", bac));
		return "bậc " + bac + (o == null ? "" : " (" + Json2.chu(o, "ten", "") + ")");
	}

	private static String liet(Map<String, Long> ds) {
		List<String> ra = new ArrayList<>();
		ds.forEach((ma, so) -> ra.add(so(so) + " " + NguyenLieu.ten(ma)));
		return String.join(", ", ra);
	}

	/** Món đang cầm mà lò nhận ra: có dấu và còn dữ liệu. */
	private static @Nullable JsonObject duLieuCam(ItemStack s) {
		String ma = Mon2.ma(s);
		return ma.isEmpty() ? null : Mon2.duLieu(ma);
	}

	public static boolean biKhoa(ItemStack s) {
		CompoundTag dau = Mon2.dau(s);
		return dau != null && dau.contains("khoa") && dau.getBooleanOr("khoa", true);
	}

	/** Bậc để tính tiền trả: lấy số nhỏ hơn giữa dấu trên món và tệp dữ liệu. */
	private static int bacTinh(ItemStack s, JsonObject mon) {
		int bac = Mon2.bac(s), tep = Json2.nguyen(mon, "bac", 0);
		return tep > 0 ? Math.min(bac, tep) : bac;
	}

	private static String dauHoi(ItemStack s) {
		return seri(s) + "|" + Mon2.ma(s) + "|" + Mon2.bac(s);
	}

	private static void vePhanGiai(ServerPlayer p, Man man) {
		ItemStack s = p.getMainHandItem();
		JsonObject mon = duLieuCam(s);
		if (mon == null) {
			man.them(Khoi.dong("Cầm vũ khí hoặc công cụ có bậc lò ở tay chính rồi mở lại trang này."));
			return;
		}
		man.them(Khoi.the(s.getHoverName().getString() + ", " + tenBac(Mon2.bac(s))));
		if (biKhoa(s)) {
			man.them(Khoi.dong("Món này đang khoá nên không phân giải được.").mau("red"));
			return;
		}
		Map<String, Long> duoc = hoan(loai(mon), bacTinh(s, mon), LoPhu::gia);
		man.them(Khoi.dong(duoc.isEmpty() ? "Phân giải món này không thu lại được gì." : "Thu lại: " + liet(duoc)).mau(duoc.isEmpty() ? "red" : "gold"));
		man.them(Khoi.dong("Món mất hẳn, cả phép đã phù, vết khắc và sổ lò. Không lấy lại được."));
		String phat = khoaPhatLai(loai(mon), Mon2.ma(s));
		if (!phat.isEmpty() && HoSo.docSo(p, phat) > 0) man.them(Khoi.dong("Phân giải xong, lò lại cho bạn món bậc I của vai này, không lấy gì."));
		if (conHan(HOI.get(p.getUUID()), dauHoi(s), Nhip2.tick())) {
			man.them(Khoi.dong("Bấm thêm lần nữa trong 10 giây là phân giải.").mau("yellow"));
			man.nut("chot", "Phân giải thật");
		} else man.nut("hoi", "Phân giải");
	}

	private static void bamPhanGiai(ServerPlayer p, String nut) {
		ItemStack s = p.getMainHandItem();
		JsonObject mon = duLieuCam(s);
		Hoi h = HOI.remove(p.getUUID());
		if (!p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) Chu.nhanh(p, "Đứng dậy rồi hãy phân giải.", ChatFormatting.RED);
		else if (mon != null && !biKhoa(s)) {
			// nút chốt đã quá hạn hoặc vẽ cho món khác thì không được tính là lần bấm thứ nhất của món đang cầm
			if (nut.equals("hoi")) HOI.put(p.getUUID(), new Hoi(dauHoi(s), Nhip2.tick()));
			else if (nut.equals("chot") && conHan(h, dauHoi(s), Nhip2.tick())) phanGiai(p, s, mon);
		}
		So2.moTrang(p, "phan_giai");
	}

	/** Lấy món và cộng nguyên liệu trong cùng một tick. Cộng thẳng, không qua hệ số rơi, nếu không sẽ sinh lời. */
	private static void phanGiai(ServerPlayer p, ItemStack s, JsonObject mon) {
		Map<String, Long> duoc = hoan(loai(mon), bacTinh(s, mon), LoPhu::gia);
		String ten = s.getHoverName().getString(), ma = Mon2.ma(s), seri = seri(s);
		if (s.getCount() > 1) s.shrink(1);
		else p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		duoc.forEach((nl, so) -> NguyenLieu.cong(p, nl, so));
		Map<String, Dem> cho = CHO.get(p.getUUID());
		if (cho != null) cho.remove(seri);
		CAM.remove(p.getUUID());
		String phat = khoaPhatLai(loai(mon), ma);
		if (!phat.isEmpty() && HoSo.docSo(p, phat) > 0) HoSo.ghiSo(p, phat, 0);
		Khoi2.LOG.info("[2.0] {} phan giai {} thu {}", p.getGameProfile().name(), ma, duoc);
		Chu.chat(p, "Đã phân giải " + ten + (duoc.isEmpty() ? ", không thu lại gì." : ", thu lại " + liet(duoc) + "."), ChatFormatting.AQUA);
	}

	private static void veSo(ServerPlayer p, Man man) {
		ItemStack s = p.getMainHandItem();
		CompoundTag dau = Mon2.dau(s);
		if (dau == null) {
			man.them(Khoi.dong("Cầm món cần đọc ở tay chính rồi mở lại trang này."));
			return;
		}
		Dem d = doc(dau).gop(CHO.getOrDefault(p.getUUID(), Map.of()).getOrDefault(seri(s), Dem.RONG));
		CompoundTag lo = dau.getCompoundOrEmpty("lo");
		String nguoi = lo.getStringOr("nguoi", "");
		man.them(Khoi.the(s.getHoverName().getString() + ", " + tenBac(Mon2.bac(s))));
		JsonObject mon = duLieuCam(s);
		String vaiTro = mon != null && loai(mon) == Loai.DOC_BAN ? "Người cầm đầu tiên: " : "Người rèn: ";
		man.them(Khoi.dong(nguoi.isEmpty() ? "Sổ chưa ghi tên ai." : vaiTro + nguoi + ", ngày game thứ " + so(lo.getLongOr("ngay", 0))));
		man.them(Khoi.dong("Quái đã hạ: " + so(d.quai)));
		man.them(Khoi.dong("Boss đã góp sức hạ: " + so(d.boss)));
		man.them(Khoi.dong("Đòn nặng nhất: " + String.format(Locale.GERMANY, "%,.1f", d.nang)));
		int n = moc(d.quai);
		if (n < MOC.length) man.them(Khoi.thanh("Mốc kế: " + so(MOC[n]) + " quái", (double) d.quai / MOC[n]));
		else man.them(Khoi.dong("Đã qua mọi mốc của sổ lò.").mau("gold"));
	}
}
