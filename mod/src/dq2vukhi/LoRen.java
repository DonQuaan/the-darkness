package dq2vukhi;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Noi;
import dq2nen.Qua2;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dqchung.Guc;
import dqchung.HoSo;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;

/**
 * Lò rèn mười hai bậc: nâng món cây cay_&lt;vai&gt;_&lt;bậc&gt;[_a|_b] lên bậc kế, đổi nhánh, phát món bậc I, rèn đồ nghề. Không may rủi: đủ thì lên.
 * Mọi việc kiểm, dựng, trừ, thay nằm trọn trong một lần gọi ở luồng server; dựng hỏng thì chưa trừ gì. Trang bấm nằm ở TrangLo.
 */
public final class LoRen implements Goi2 {
	/** Giá đồ nghề so với giá lên cùng bậc. */
	static final double HE_DO_NGHE = 0.6;
	static final Map<String, Long> GIA_DOI_NHANH = Map.of("sap_rang_dong", 1L);
	private static final Pattern CAY = Pattern.compile("cay_([a-z_]+)_(\\d\\d)(?:_([ab]))?");

	/** Chỗ lấy số và trừ nguyên liệu của một người; bài thử thay bằng sổ giả. */
	interface Vi {
		/** Số trong hồ sơ theo khoá. */
		long so(String khoa);

		/** Trừ đủ cả bảng hoặc không trừ gì. */
		boolean tru(Map<String, Long> gia);
	}

	/** Một thứ phải có: tên, đang có, cần, kiếm ở đâu. */
	record Can(String ten, long co, long can, String oDau) {
		boolean du() {
			return co >= can;
		}
	}

	/** mon rỗng khi không xong, loi nói vì sao. */
	record KetQua(ItemStack mon, String loi) {
		static KetQua hong(String loi) {
			return new KetQua(ItemStack.EMPTY, loi);
		}

		boolean xong() {
			return !mon.isEmpty();
		}
	}

	@Override
	public void dangKy() {
		// hỏi qua Noi.bac: đã nhớ 10 tick, và trả 0 khi loại món đang cầm bị tắt công tắc
		LopDon.them("bac.thu", LuatDon.BAC, d -> d.nguoiDanh() || !Bat.co("bac") ? 1 : chiu(bac(Noi.bac.bac(d.nguoi()))));
	}

	// ---- mã món ----

	/** Vai của một món cây, rỗng khi không phải món cây. */
	static String vaiCay(String ma) {
		Matcher m = CAY.matcher(ma);
		return m.matches() ? m.group(1) : "";
	}

	/** Bậc 1..12 ghi trong mã món cây, 0 khi không phải. */
	static int bacCay(String ma) {
		Matcher m = CAY.matcher(ma);
		int n = m.matches() ? Integer.parseInt(m.group(2)) : 0;
		return n <= 12 ? n : 0;
	}

	static String nhanhCay(String ma) {
		Matcher m = CAY.matcher(ma);
		return m.matches() && m.group(3) != null ? m.group(3) : "";
	}

	/** Mã bậc kế: tới VI là thân, từ VI sang VII theo nhánh chọn, VII tới XI giữ nhánh, XII hợp nhánh. Rỗng khi đã XII hoặc không phải món cây. */
	static String maKe(String ma, String nhanhChon) {
		int n = bacCay(ma);
		if (n < 1 || n > 11) return "";
		String nhanh = nhanhCay(ma).isEmpty() ? nhanhChon : nhanhCay(ma);
		String goc = "cay_" + vaiCay(ma) + "_" + String.format(Locale.ROOT, "%02d", n + 1);
		if (n < 6 || n == 11) return goc;
		return nhanh.equals("a") || nhanh.equals("b") ? goc + "_" + nhanh : "";
	}

	/** Cùng bậc, nhánh kia; rỗng khi món chưa hoặc không còn rẽ nhánh. */
	static String maDoiNhanh(String ma) {
		return switch (nhanhCay(ma)) {
			case "a" -> ma.substring(0, ma.length() - 1) + "b";
			case "b" -> ma.substring(0, ma.length() - 1) + "a";
			default -> "";
		};
	}

	// ---- giá và điều kiện ----

	static @Nullable JsonObject bac(int so) {
		return so < 1 ? null : Kho2.mot("bac", (so < 10 ? "b0" : "b") + so);
	}

	/** Hệ số sát thương phải chịu khi cầm món bậc này. */
	static double chiu(@Nullable JsonObject bac) {
		return bac == null ? 1 : 1 / Math.max(1, Json2.so(bac, "thu", 1));
	}

	/** Nguyên liệu phải trừ, làm tròn lên. Rỗng nghĩa là bậc chưa mở. Vật Chứng là điều kiện chứ không bao giờ bị trừ. */
	static Map<String, Long> gia(@Nullable JsonObject bac, double he) {
		Map<String, Long> ra = new LinkedHashMap<>();
		if (bac != null && bac.get("gia") instanceof JsonObject g) for (String k : g.keySet()) {
			// bớt một phần tỉ để 0,6 x 5 không thành 3,0000001 rồi tròn lên 4
			long n = (long) Math.ceil(Json2.so(g, k, 0) * he - 1e-9);
			if (n > 0 && !k.equals("vat_chung")) ra.put(k, n);
		}
		return ra;
	}

	/** Giá đồ nghề bậc này. Bậc I không có giá trong bảng (món cây bậc I được phát), nên đồ nghề bậc I tính theo giá lên bậc II. */
	static Map<String, Long> giaDoNghe(int bac) {
		return gia(bac(bac == 1 ? 2 : bac), HE_DO_NGHE);
	}

	static List<Can> canGia(Map<String, Long> gia, ToLongFunction<String> so) {
		List<Can> ra = new ArrayList<>();
		gia.forEach((ma, n) -> ra.add(new Can(NguyenLieu.ten(ma), so.applyAsLong("nl." + ma), n, nguon(ma))));
		return ra;
	}

	/** Mọi thứ phải có để lên bậc này: giá, Vật Chứng, hạng boss, và thử lửa khi canLua. */
	static List<Can> can(JsonObject bac, String vai, boolean canLua, ToLongFunction<String> so) {
		List<Can> ra = canGia(gia(bac, 1), so);
		JsonObject dk = bac.get("dieu_kien") instanceof JsonObject o ? o : new JsonObject();
		int chung = Json2.nguyen(dk, "vat_chung", 0);
		if (chung > 0) ra.add(new Can(NguyenLieu.ten("vat_chung") + " (không mất)", so.applyAsLong("nl.vat_chung"), chung, nguon("vat_chung")));
		String hang = Json2.chu(dk, "boss_hang", "");
		if (!hang.isEmpty()) ra.add(new Can("Hạ một boss hạng " + hang + (hang.equals("S") ? "" : " trở lên"), Math.min(1, daHa(hang, so)), 1, "Tìm sân boss trong Miền Thắp Đêm hoặc đi raid."));
		if (canLua) ra.add(new Can("Qua trận thử lửa", Math.min(1, so.applyAsLong("bac.thulua." + vai)), 1, "Mở trang thử lửa trong nhóm Lò Rèn khi đang cầm món này."));
		return ra;
	}

	/** Số boss đã hạ ở hạng này hoặc hạng cao hơn (B, A, S): hạ con khó hơn thì khỏi phải quay lại tìm con dễ. Hạng lạ chỉ tính đúng hạng ấy. */
	static long daHa(String hang, ToLongFunction<String> so) {
		String bac = "bas", h = hang.toLowerCase(Locale.ROOT);
		int tu = h.length() == 1 ? bac.indexOf(h) : -1;
		if (tu < 0) return so.applyAsLong("boss2.hang." + h);
		long ra = 0;
		for (int i = tu; i < bac.length(); i++) ra += so.applyAsLong("boss2.hang." + bac.charAt(i));
		return ra;
	}

	static String nguon(String nguyenLieu) {
		JsonObject b = Kho2.mot("bang", "nguyenlieu");
		return b != null && b.get("muc") instanceof JsonObject m && m.get(nguyenLieu) instanceof JsonObject o ? Json2.chu(o, "nguon", "") : "";
	}

	// ---- dựng món ----

	/** Món mới mang theo mọi thứ của món cũ trừ mã, bậc và chỉ số. Rỗng khi mã đích không dựng được. */
	static ItemStack dung(ItemStack cu, String den, HolderLookup.Provider so) {
		ItemStack moi = Noi.mon.tao(den, bacCay(den), so);
		if (moi.isEmpty() || !Mon2.ma(moi).equals(den)) return ItemStack.EMPTY;
		// bản trơn của món cũ, để biết tên và dữ liệu nào là do người chơi hay mod khác thêm vào
		ItemStack tron = Noi.mon.tao(Mon2.ma(cu), bacCay(Mon2.ma(cu)), so);
		Component ten = cu.get(DataComponents.CUSTOM_NAME);
		if (ten != null && !ten.equals(tron.get(DataComponents.CUSTOM_NAME))) moi.set(DataComponents.CUSTOM_NAME, ten);
		ItemEnchantments phep = cu.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		if (!phep.isEmpty()) {
			var gop = new ItemEnchantments.Mutable(moi.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
			phep.entrySet().forEach(e -> gop.upgrade(e.getKey(), e.getIntValue()));
			moi.set(DataComponents.ENCHANTMENTS, gop.toImmutable());
		}
		for (TypedDataComponent<?> c : cu.getComponentsPatch().split().added()) chepThem(c, tron, moi);
		giuDong(cu, tron, moi);
		CustomData cuDl = cu.get(DataComponents.CUSTOM_DATA);
		if (cuDl != null) CustomData.update(DataComponents.CUSTOM_DATA, moi, t -> gopDau(cuDl.copyTag(), t));
		return moi;
	}

	/** Dữ liệu cũ (cấp Cường Hoá, seri, chủ, sổ lò...) đè lên dữ liệu mới, trừ mã, bậc, số bản của món mới. */
	static void gopDau(CompoundTag cu, CompoundTag moi) {
		CompoundTag dauMoi = moi.getCompoundOrEmpty("dq2").copy(), dau = dauMoi.copy();
		dau.merge(cu.getCompoundOrEmpty("dq2"));
		for (String k : List.of("m", "bac", "v")) if (dauMoi.get(k) != null) dau.put(k, dauMoi.get(k));
		moi.merge(cu);
		moi.put("dq2", dau);
	}

	/** Thành phần của mod khác (đá rune...) đi theo món; của game thì lấy theo món mới, trừ ánh lấp lánh (món mang lời nguyền) và tên đã lên nỏ. */
	private static <T> void chepThem(TypedDataComponent<T> c, ItemStack tron, ItemStack moi) {
		Identifier id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(c.type());
		boolean theo = id != null && !id.getNamespace().equals("minecraft") || c.type() == DataComponents.ENCHANTMENT_GLINT_OVERRIDE
			|| c.type() == DataComponents.CHARGED_PROJECTILES && moi.is(tron.getItem());
		if (theo && !c.value().equals(tron.get(c.type()))) moi.set(c.type(), c.value());
	}

	/** Dòng mô tả hệ khác viết lên món (Cường Hoá, rune) được giữ ở đầu; dòng của khung món (dấu dq2:) thì viết lại theo bậc mới. */
	private static void giuDong(ItemStack cu, ItemStack tron, ItemStack moi) {
		List<Component> cuaTron = tron.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines(), cuaMoi = moi.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines(), ra = new ArrayList<>();
		for (Component c : cu.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			String dau = c.getStyle().getInsertion();
			if ((dau == null || !dau.startsWith("dq2:")) && !cuaTron.contains(c) && !cuaMoi.contains(c)) ra.add(c);
		}
		if (ra.isEmpty()) return;
		ra.addAll(cuaMoi);
		moi.set(DataComponents.LORE, new ItemLore(ra.subList(0, Math.min(ra.size(), ItemLore.MAX_LINES))));
	}

	// ---- giao dịch ----

	/** Kiểm đủ, dựng món, rồi mới trừ. Hỏng ở bước nào cũng chưa mất gì. */
	static KetQua chot(List<Can> can, Map<String, Long> gia, Supplier<ItemStack> dung, Vi vi) {
		for (Can c : can) if (!c.du()) return KetQua.hong("Chưa đủ: " + c.ten + ".");
		ItemStack mon;
		try {
			mon = dung.get();
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] lo ren khong dung duoc mon", e);
			mon = ItemStack.EMPTY;
		}
		if (mon == null || mon.isEmpty()) return KetQua.hong("Lò chưa rèn được món này, nguyên liệu còn nguyên.");
		return vi.tru(gia) ? new KetQua(mon, "") : KetQua.hong("Không đủ nguyên liệu.");
	}

	/** Nâng món cũ lên mã den; bac là dữ liệu của bậc đích. */
	static KetQua nang(ItemStack cu, String den, @Nullable JsonObject bac, boolean canLua, HolderLookup.Provider so, Vi vi) {
		String ma = Mon2.ma(cu);
		if (cu.getCount() != 1 || den.isEmpty() || !den.equals(maKe(ma, "a")) && !den.equals(maKe(ma, "b"))) return KetQua.hong("Món đang cầm không lên được bậc này.");
		Map<String, Long> gia = gia(bac, 1);
		if (bac == null || gia.isEmpty()) return KetQua.hong("Bậc này chưa mở.");
		return chot(can(bac, vaiCay(ma), canLua, vi::so), gia, () -> dung(cu, den, so), vi);
	}

	static KetQua doiNhanh(ItemStack cu, HolderLookup.Provider so, Vi vi) {
		String den = maDoiNhanh(Mon2.ma(cu));
		if (cu.getCount() != 1 || den.isEmpty()) return KetQua.hong("Món đang cầm không có nhánh để đổi.");
		return chot(canGia(GIA_DOI_NHANH, vi::so), GIA_DOI_NHANH, () -> dung(cu, den, so), vi);
	}

	// ---- phần đụng người chơi ----

	static Vi vi(ServerPlayer p) {
		return new Vi() {
			@Override
			public long so(String khoa) {
				return HoSo.docSo(p, khoa);
			}

			@Override
			public boolean tru(Map<String, Long> gia) {
				return NguyenLieu.tru(p, gia);
			}
		};
	}

	/** Bậc XII cần thử lửa, chỉ khi phần thử lửa đang mở. */
	static boolean canLua() {
		return Bat.co("bac.khac");
	}

	/** Lý do lúc này không rèn được, rỗng là được. */
	static String chan(ServerPlayer p, String congTac) {
		if (!Bat.co("bac")) return "Lò rèn đang nghỉ.";
		if (!Bat.co(congTac)) return "Loại đồ này đang nghỉ.";
		return !p.isAlive() || p.isSpectator() || Guc.dangGuc(p) ? "Đứng dậy rồi hãy rèn." : "";
	}

	/** Nâng bậc (hoặc đổi nhánh khi den là nhánh kia) món ở tay chính, thay ngay tại chỗ. */
	static KetQua nangTay(ServerPlayer p, String den) {
		String chan = chan(p, "nd.vukhi");
		if (!chan.isEmpty()) return KetQua.hong(chan);
		ItemStack cu = p.getMainHandItem();
		boolean doi = !den.isEmpty() && den.equals(maDoiNhanh(Mon2.ma(cu)));
		KetQua k = doi ? doiNhanh(cu, p.registryAccess(), vi(p)) : nang(cu, den, bac(bacCay(den)), bacCay(den) == 12 && canLua(), p.registryAccess(), vi(p));
		if (k.xong()) {
			p.setItemInHand(InteractionHand.MAIN_HAND, k.mon);
			tieng(p);
		}
		return k;
	}

	static boolean daPhat(ServerPlayer p, String vai) {
		return HoSo.docSo(p, "bac.phat." + vai) > 0;
	}

	/** Giá nhận món bậc I: lượt đầu của vai không lấy gì, làm mất rồi thì nhận lại bằng giá đồ nghề bậc I. */
	static Map<String, Long> giaBacMot(boolean lai) {
		return lai ? giaDoNghe(1) : Map.of();
	}

	static KetQua bacMot(String ma, boolean lai, HolderLookup.Provider so, Vi vi) {
		Map<String, Long> gia = giaBacMot(lai);
		if (lai && gia.isEmpty()) return KetQua.hong("Lò chưa có giá để rèn lại món này.");
		return chot(canGia(gia, vi::so), gia, () -> Noi.mon.tao(ma, 1, so), vi);
	}

	/** Món bậc I của một vai; lai là nhận lại có trả giá. Túi đầy thì Qua2 giữ hộ. */
	static KetQua nhanBacMot(ServerPlayer p, String vai, boolean lai) {
		String ma = "cay_" + vai + "_01", chan = chan(p, "nd.vukhi");
		if (!chan.isEmpty()) return KetQua.hong(chan);
		if (Mon2.duLieu(ma) == null) return KetQua.hong("Vai này chưa có vũ khí.");
		// màn cũ còn ghi "không lấy gì" thì không được trừ của người chơi, và ngược lại
		if (daPhat(p, vai) != lai) return KetQua.hong("Trang này cũ rồi, xem lại rồi bấm.");
		KetQua k = bacMot(ma, lai, p.registryAccess(), vi(p));
		if (k.xong()) {
			HoSo.ghiSo(p, "bac.phat." + vai, 1);
			Qua2.trao(p.level().getServer(), p.getUUID(), ma, 1, 1, "lò rèn");
			tieng(p);
		}
		return k;
	}

	/** Mã đồ rèn thẳng được (nguon lo_ren rỗng), không kể món cây; xếp theo bậc. */
	static List<String> doNghe() {
		List<String> ra = new ArrayList<>(Mon2.theoNguon("lo_ren", ""));
		ra.removeIf(m -> !vaiCay(m).isEmpty());
		ra.sort(Comparator.comparingInt(LoRen::bacCua).thenComparing(Comparator.naturalOrder()));
		return ra;
	}

	static int bacCua(String ma) {
		JsonObject o = Mon2.duLieu(ma);
		return o == null ? 0 : Json2.nguyen(o, "bac", 0);
	}

	static String congTac(String ma) {
		return Kho2.mot("vukhi", ma) != null ? "nd.vukhi" : "nd.congcu";
	}

	static KetQua renDoNghe(ServerPlayer p, String ma) {
		String chan = chan(p, congTac(ma));
		if (!chan.isEmpty()) return KetQua.hong(chan);
		if (!doNghe().contains(ma)) return KetQua.hong("Lò không rèn món này.");
		int n = bacCua(ma);
		Map<String, Long> gia = giaDoNghe(n);
		if (gia.isEmpty()) return KetQua.hong("Bậc này chưa mở.");
		Vi vi = vi(p);
		KetQua k = chot(canGia(gia, vi::so), gia, () -> Noi.mon.tao(ma, n, p.registryAccess()), vi);
		if (k.xong()) {
			Qua2.trao(p.level().getServer(), p.getUUID(), ma, n, 1, "lò rèn");
			tieng(p);
		}
		return k;
	}

	private static void tieng(ServerPlayer p) {
		p.level().playSound(null, p.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 1, 1);
	}
}
