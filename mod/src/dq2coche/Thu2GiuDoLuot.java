package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Khoi2;
import dq2nen.KhungCoChe;
import dq2nen.Qua2;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.ManHinh;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Một lượt của một trong bốn bài giu-do: dựng sàn, phát đồ, gửi, rút, đối chiếu. Cách làm của từng cơ chế nằm ở {@link Thu2GiuDoMuc}.
 * Khác mọi bài thử khác: bài 1 tới 3 xong thì KHÔNG dọn, người giả ở lại trong server, vì cho họ thoát là game lưu túi và SoTG xả sổ, che mất chỗ cần thử.
 */
final class Thu2GiuDoLuot {
	static final String TEN_A = "ThuGiuDoA", TEN_B = "ThuGiuDoB", TEN_C = "ThuGiuDoC";
	/** Đặt khối thẳng: không báo khối bên cạnh, không trào đồ trong rương ra khi thay. */
	static final int CO = 2 | 16 | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
	static final int NUA = 20;
	/** Các thao tác liền nhau của một người cách nhau chừng này tick: vài cơ chế bắt nghỉ 10 tick giữa hai lần bấm. */
	private static final int GIAN = 12;
	/** Dài hơn một vòng xả sổ của SoTG (600 tick): sổ chắc chắn đã xuống đĩa một lần sau lượt gửi, nên giết máy lúc nào cũng rơi đúng chỗ cần thử. */
	private static final int QUA_VONG_XA = 640;
	/** Hoãn lượt tự lưu của game từ mốc tới lúc giết: một giờ là quá đủ cho một bài. */
	private static final int HOAN_TU_LUU = 72000;

	final BaiThu2.Bai b;
	final MinecraftServer s;
	final ServerLevel w;
	final BlockPos san;
	private final int chang;
	private final List<Thu2GiuDoMuc.Muc> muc;
	/** Kết quả của bài trước và của bài này: {chang, phien, tat_thuong?, congtac: {khoá: bật}, muc: {mã: {moc, giu, hao, hong?}}}. */
	private JsonObject truoc;
	private final JsonObject nay = new JsonObject();
	private int lanLuuMoc;

	Thu2GiuDoLuot(BaiThu2.Bai b, int chang) {
		this.b = b;
		this.chang = chang;
		s = b.s;
		w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		san = new BlockPos(sinh.getX() + 160, 230, sinh.getZ() + 160);
		muc = new Thu2GiuDoMuc(this).tatCa();
	}

	// ---------- Soạn bài ----------
	void soan() {
		if (chayChung()) {
			boQua("giu-do-" + chang, "bai nay phai chay rieng tung lenh, giua hai bai la mot lan giet hay tat may");
			return;
		}
		truoc = Thu2GiuDo.doc(s);
		String loi = Thu2GiuDo.tuChoi(truoc, chang, Thu2GiuDo.PHIEN);
		if (!loi.isEmpty()) {
			b.kiem("khong chay: " + loi, false, Thu2GiuDo.tep(s));
			return;
		}
		nay.addProperty("chang", chang);
		nay.addProperty("phien", Thu2GiuDo.PHIEN);
		nay.add("muc", new JsonObject());
		for (Thu2GiuDoMuc.Muc m : muc) nay.getAsJsonObject("muc").add(m.ma(), new JsonObject());
		congTac();
		if (chang == 1) b.lam(this::dungSan); // trước khi gọi người, không thì họ rơi khỏi độ cao này
		goi(TEN_A);
		goi(TEN_B);
		goi(TEN_C);
		b.doi("san duoc nap", 400, () -> w.isPositionEntityTicking(o(-NUA, 1, -NUA)) && w.isPositionEntityTicking(o(NUA, 1, NUA)));
		if (chang > 1) doiChieu();
		if (chang == Thu2GiuDo.CHANG) {
			rut();
			b.lam(() -> { for (Thu2GiuDoMuc.Muc m : muc) ketThuc(m); });
			don();
			return;
		}
		phatDo();
		luuMoc();
		gui();
		if (chang == 2) {
			luuMoc();
			rut();
			// C thoát: game chỉ ghi túi của C, còn sổ thì xả hết. A và B, hai người vừa rút đồ, phải không bị bỏ lại phía sau
			b.lam(() -> b.lenh("player " + TEN_C + " kill"));
			b.doi(TEN_C + " thoat", 200, () -> b.nguoi(TEN_C) == null);
		} else b.nghi(QUA_VONG_XA);
		chunkXuongDia();
		if (chang < Thu2GiuDo.CHANG - 1) b.lam(() -> b.kiem("khong luot luu the gioi nao xen giua moc va luc giet (co thi luot giet nay vo nghia, chay lai tu bai 1)", Thu2GiuDo.lanLuu == lanLuuMoc,
			Thu2GiuDo.lanLuu - lanLuuMoc));
		b.lam(() -> Thu2GiuDo.ghi(s, nay));
		b.doi("tep ket qua xuong dia", 200, () -> Thu2GiuDo.daXuongDia(s));
		b.lam(() -> ghi(Thu2GiuDo.viecNguoiLam(chang)));
	}

	/** Mốc: túi, sổ, chunk cùng xuống đĩa. Sau đó hoãn lượt tự lưu 5 phút của game, không thì nó có thể rơi đúng trước lúc giết và che mất lỗi. */
	private void luuMoc() {
		b.lam(() -> {
			b.lenh("save-all flush");
			truong(MinecraftServer.class, "ticksUntilAutosave").setInt(s, HOAN_TU_LUU);
			lanLuuMoc = Thu2GiuDo.lanLuu;
		});
		b.nghi(20);
	}

	/** Đang chạy trong lượt "mọi bài" (/dq20 thu không tên). */
	private static boolean chayChung() {
		try {
			return ((Deque<?>) truong(BaiThu2.class, "HANG").get(null)).size() > 1;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private void congTac() {
		b.lam(() -> {
			// bài 1 chạy lại giữa chừng: công tắc đang là do bài bật, trạng thái gốc vẫn ở tệp cũ
			boolean doMoi = truoc == null || !truoc.has("congtac") || Json2.nguyen(truoc, "chang", 0) == Thu2GiuDo.CHANG;
			JsonObject cu = doMoi ? new JsonObject() : truoc.getAsJsonObject("congtac");
			if (doMoi) {
				for (String k : List.of("cc", "nd")) cu.addProperty(k, Bat.co(k));
				CongTac.dat("cc", true); // cha tắt thì hỏi con nào cũng ra tắt: bật cha rồi mới đọc con
				for (Thu2GiuDoMuc.Muc m : muc) cu.addProperty("cc." + m.ma(), Bat.co("cc." + m.ma()));
			}
			nay.add("congtac", cu);
			CongTac.dat("nd", false);
			for (Thu2GiuDoMuc.Muc m : muc) CongTac.dat("cc." + m.ma(), true);
		});
	}

	private void goi(String ten) {
		b.lam(() -> { if (b.nguoi(ten) == null) b.lenh("player " + ten + " spawn"); });
		b.doi("nguoi gia " + ten + " vao", 200, () -> b.nguoi(ten) != null);
		b.nghi(5); // hồ sơ của người giả được nạp sau sự kiện vào server
		b.lam(() -> {
			ServerPlayer p = b.nguoi(ten);
			p.setGameMode(GameType.SURVIVAL);
			p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1_000_000, 4, false, false));
			p.setHealth(p.getMaxHealth());
			TreoMay.ep(p.getUUID(), false);
			dua(p, ten.equals(TEN_A) ? 0 : ten.equals(TEN_B) ? 3 : -3, 0);
		});
	}

	private void dungSan() {
		for (int y = 0; y <= 9; y++) for (int x = -NUA; x <= NUA; x++) for (int z = -NUA; z <= NUA; z++) {
			boolean mep = Math.max(Math.abs(x), Math.abs(z)) == NUA;
			dat(x, y, z, (y == 0 ? Blocks.SEA_LANTERN : mep && y <= 4 ? Blocks.BARRIER : Blocks.AIR).defaultBlockState());
		}
		ghi("san o " + san.toShortString());
	}

	/** Mọi cơ chế về sổ trống, ba người về túi trống, rồi phát đồ và chốt mốc. */
	private void phatDo() {
		b.lam(() -> {
			for (Thu2GiuDoMuc.Muc m : muc) xoaSo(m.ma());
			for (ServerPlayer p : List.of(a(), b2(), c())) {
				p.closeContainer();
				p.getInventory().clearContent();
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				SoTG.so("qua").remove(p.getStringUUID());
			}
			SoTG.ghi("qua");
		});
		b.nghi(3);
		for (Thu2GiuDoMuc.Muc m : muc) lam(m, "phat do", m.nen());
		b.lam(() -> { for (Thu2GiuDoMuc.Muc m : muc) if (!hong(m)) cua(nay, m).add("moc", m.tong().get()); });
	}

	private void gui() {
		for (Thu2GiuDoMuc.Muc m : muc) {
			for (Thu2GiuDoMuc.Buoc x : m.gui()) buoc(m, "gui", x);
			lam(m, "gui", () -> {
				long giu = m.giu().getAsLong();
				List<String> lech = Thu2GiuDo.lech(cua(nay, m).getAsJsonObject("moc"), m.tong().get(), null, false);
				kiem(m, "gui vao so, tong khong doi", giu > 0 && lech.isEmpty(), "so giu " + giu + ", " + m.tong().get() + (lech.isEmpty() ? "" : ", lech " + lech));
				cua(nay, m).addProperty("giu", giu);
			});
		}
	}

	private void rut() {
		for (Thu2GiuDoMuc.Muc m : muc) {
			if (!m.khongRut().isEmpty()) {
				b.lam(() -> boQua(m.ma() + " (rut)", m.khongRut()));
				continue;
			}
			lam(m, "tinh hao", () -> cua(nay, m).add("hao", new JsonObject()));
			for (Thu2GiuDoMuc.Buoc x : m.rut().theo(chang)) buoc(m, "rut", x);
			if (chang == 2) lam(m, "rut", () -> {
				List<String> lech = Thu2GiuDo.lech(cua(nay, m).getAsJsonObject("moc"), m.tong().get(), hao(nay, m), true);
				kiem(m, "rut ra, tong khong doi", m.giu().getAsLong() == 0 && lech.isEmpty(), "so con " + m.giu().getAsLong() + ", " + m.tong().get() + (lech.isEmpty() ? "" : ", lech " + lech));
			});
		}
	}

	/** Ngay sau khi mở lại, trước mọi thao tác: thứ trong sổ cộng thứ trên người phải đúng bằng mốc bài trước ghi. */
	private void doiChieu() {
		b.lam(() -> {
			boolean tat = Json2.co(truoc, "tat_thuong", false);
			b.kiem("lan dung truoc dung kieu bai can", Thu2GiuDo.dungKieuDung(chang, tat), tat ? "da tat binh thuong" : "tien trinh bi giet");
			for (Thu2GiuDoMuc.Muc m : muc) {
				JsonObject t = cua(truoc, m);
				if (t.has("hong") || !t.has("moc")) {
					boQua(m.ma(), "bai " + (chang - 1) + " chua lam xong co che nay nen khong co moc de so");
					continue;
				}
				try {
					long giu = m.giu().getAsLong();
					JsonObject co = m.tong().get();
					List<String> lech = Thu2GiuDo.lech(t.getAsJsonObject("moc"), co, hao(truoc, m), giu == 0);
					String thay = "so giu " + giu + ", tong " + co + ", moc " + t.get("moc") + (lech.isEmpty() ? "" : ", LECH " + lech);
					b.kiem(m.ma() + " " + (chang == Thu2GiuDo.CHANG ? "sau khi tat may binh thuong" : "sau lan giet thu " + (chang - 1)) + ": so cong nguoi dung bang moc", lech.isEmpty(), thay);
					// tắt bình thường thì không được lùi về bản lưu trước: thứ vừa gửi phải còn nằm trong sổ
					if (chang == Thu2GiuDo.CHANG) b.kiem(m.ma() + " tat may binh thuong: so van giu du", giu == Json2.nguyen(t, "giu", 0), giu + " / " + Json2.nguyen(t, "giu", 0));
				} catch (RuntimeException | LinkageError e) {
					b.kiem(m.ma() + " nem loi luc dem", false, e);
				}
			}
			if (chang == Thu2GiuDo.CHANG) for (Thu2GiuDoMuc.Muc m : muc) nay.getAsJsonObject("muc").add(m.ma(), cua(truoc, m).deepCopy());
		});
	}

	private void ketThuc(Thu2GiuDoMuc.Muc m) {
		if (hong(m) || !cua(nay, m).has("moc")) return;
		List<String> lech = Thu2GiuDo.lech(cua(nay, m).getAsJsonObject("moc"), m.tong().get(), hao(nay, m), m.khongRut().isEmpty());
		long con = m.giu().getAsLong();
		b.kiem(m.ma() + " rut het: nguoi giu dung moc" + (m.khongRut().isEmpty() ? ", so trong" : ""), lech.isEmpty() && (con == 0 || !m.khongRut().isEmpty()), "so con " + con + ", " + m.tong().get() + (lech.isEmpty() ? "" : ", LECH " + lech));
	}

	/** Bài 4: trả server về như trước bài 1. */
	private void don() {
		b.don(() -> {
			for (Thu2GiuDoMuc.Muc m : muc) xoaSo(m.ma());
			for (Mob m : w.getEntitiesOfClass(Mob.class, AABB.encapsulatingFullBlocks(o(-NUA, 0, -NUA), o(NUA, 9, NUA)))) m.discard(); // kẻ bị treo thưởng không tự tan
			for (int y = 9; y >= 0; y--) for (int x = -NUA; x <= NUA; x++) for (int z = -NUA; z <= NUA; z++) dat(x, y, z, Blocks.AIR.defaultBlockState());
			for (String t : List.of(TEN_A, TEN_B, TEN_C)) {
				ServerPlayer p = b.nguoi(t);
				if (p == null) continue;
				SoTG.so("qua").remove(p.getStringUUID());
				p.getInventory().clearContent();
				p.setRespawnPosition(null, false);
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				TreoMay.ep(p.getUUID(), null);
				b.lenh("player " + t + " kill");
			}
			SoTG.ghi("qua");
			truoc.getAsJsonObject("congtac").entrySet().forEach(e -> { if (!e.getKey().equals("cc")) CongTac.dat(e.getKey(), e.getValue().getAsBoolean()); });
			CongTac.dat("cc", Json2.co(truoc.getAsJsonObject("congtac"), "cc", false));
			Thu2GiuDo.ghi(s, nay);
			ghi(Thu2GiuDo.viecNguoiLam(chang));
		});
	}

	/** Khối và đồ trong thùng do game ghi theo lượt riêng của nó: đợi tới khi chunk có đồ của bài đã được ghi, để lượt giết không rơi vào khoảng ấy. */
	private void chunkXuongDia() {
		Set<BlockPos> cho = new HashSet<>();
		int[] n = {0};
		b.lam(() -> { for (int[] x : Thu2GiuDoMuc.CHO_CO_DO) cho.add(o(x[0], 1, x[1])); });
		b.doi("chunk xuong dia", 1300, () -> {
			cho.removeIf(x -> !w.getChunkAt(x).isUnsaved());
			return cho.isEmpty() || ++n[0] >= 1200;
		});
		b.nghi(60); // luồng đĩa của game viết nốt
		b.lam(() -> {
			if (!cho.isEmpty()) ghi("sau " + n[0] + " tick game van chua ghi chunk o " + cho.stream().map(BlockPos::toShortString).toList() + ": dong tuyen_goong va khoi_phuc_nha o bai sau co the lech vi ly do nay");
			ghi("chua thu: giet trong khoang giua luc game ghi chunk va luc SoTG xa so (toi da 30 giay sau moi lan goong lay, do hang va moi lan dung lai nha)");
		});
	}

	// ---------- Bước của một cơ chế: ném lỗi thì cơ chế ấy hỏng và im, các cơ chế khác vẫn thử tiếp ----------
	private JsonObject cua(JsonObject tep, Thu2GiuDoMuc.Muc m) { return tep.getAsJsonObject("muc").has(m.ma()) ? tep.getAsJsonObject("muc").getAsJsonObject(m.ma()) : new JsonObject(); }

	JsonObject hao(String ma) { return nay.getAsJsonObject("muc").getAsJsonObject(ma).getAsJsonObject("hao"); }

	private JsonObject hao(JsonObject tep, Thu2GiuDoMuc.Muc m) { return cua(tep, m).getAsJsonObject("hao"); }

	private boolean hong(Thu2GiuDoMuc.Muc m) { return cua(nay, m).has("hong"); }

	private void kiem(Thu2GiuDoMuc.Muc m, String y, boolean dung, Object thay) {
		b.kiem(m.ma() + " " + y, dung, thay);
		if (!dung) cua(nay, m).addProperty("hong", y);
	}

	private void lam(Thu2GiuDoMuc.Muc m, String viec, BaiThu2.Viec v) {
		b.lam(() -> thu(m, viec, v));
	}

	private void thu(Thu2GiuDoMuc.Muc m, String viec, BaiThu2.Viec v) {
		if (hong(m)) return;
		try {
			v.chay();
		} catch (Exception | LinkageError e) {
			kiem(m, "nem loi luc " + viec, false, e);
			Khoi2.LOG.error("[Thu] giu-do-{}: loi o {}", chang, m.ma(), e);
		}
	}

	private void buoc(Thu2GiuDoMuc.Muc m, String viec, Thu2GiuDoMuc.Buoc x) {
		if (x.doi() != null) {
			int[] n = {0};
			b.doi(m.ma() + " " + viec, 1300, () -> hong(m) || dung(m, viec, x.doi()) || ++n[0] >= 1200);
		}
		lam(m, viec, x.viec());
		b.nghi(GIAN);
	}

	private boolean dung(Thu2GiuDoMuc.Muc m, String viec, BooleanSupplier doi) {
		boolean[] ra = {false};
		thu(m, viec, () -> ra[0] = doi.getAsBoolean());
		return ra[0];
	}

	// ---------- Đồ nghề cho Thu2GiuDoMuc ----------
	private static void ghi(String chu) { Khoi2.LOG.info("[Thu] GHI giu-do: {}", chu); }

	private static void boQua(String dong, String vi) { Khoi2.LOG.info("[Thu] BO QUA {}: {}", dong, vi); }

	ServerPlayer a() { return b.nguoi(TEN_A); }

	ServerPlayer b2() { return b.nguoi(TEN_B); }

	/** Người thoát ở cuối bài 2; chỉ sổ kho báu dùng, để có một lượt chuyển mà bên giao thoát còn bên nhận ở lại. */
	ServerPlayer c() { return b.nguoi(TEN_C); }

	static KhungCoChe cc(String ma) {
		return KhungCoChe.tatCa().stream().filter(k -> k.ma.equals(ma)).findFirst().orElseThrow(() -> new IllegalStateException("chua mo co che " + ma));
	}

	private static void xoaSo(String ma) {
		JsonObject so = SoTG.so("cc_" + ma);
		for (String k : List.copyOf(so.keySet())) so.remove(k);
		SoTG.ghi("cc_" + ma);
	}

	static Field truong(Class<?> lop, String ten) throws ReflectiveOperationException {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	BlockPos o(int x, int y, int z) { return san.offset(x, y, z); }

	void dat(int x, int y, int z, BlockState k) {
		if (w.getBlockState(o(x, y, z)) != k) w.setBlock(o(x, y, z), k, CO);
	}

	void dua(ServerPlayer p, int x, int z) {
		p.setDeltaMovement(Vec3.ZERO);
		p.teleportTo(w, san.getX() + x + 0.5, san.getY() + 1, san.getZ() + z + 0.5, Set.of(), p.getYRot(), p.getXRot(), false);
	}

	void nhin(ServerPlayer p, Vec3 cho) { p.lookAt(EntityAnchorArgument.Anchor.EYES, cho); }

	/** Bỏ món vào ô trống đầu tiên, không gộp với chồng đang có. */
	static void them(ServerPlayer p, ItemStack mon) {
		var tui = p.getInventory();
		for (int i = 0; i < 36; i++) if (tui.getItem(i).isEmpty()) {
			tui.setItem(i, mon);
			return;
		}
		throw new IllegalStateException("tui day luc phat do");
	}

	/** Đưa chồng đầu tiên hợp loai ra ô đang cầm; món đang ở ô ấy đổi chỗ với nó. */
	static void cam(ServerPlayer p, Predicate<ItemStack> loai) {
		var tui = p.getInventory();
		for (int i = 0; i < 36; i++) {
			if (!loai.test(tui.getItem(i))) continue;
			ItemStack mon = tui.getItem(i), cu = tui.getItem(0);
			if (i != 0) {
				tui.setItem(i, cu);
				tui.setItem(0, mon);
			}
			tui.setSelectedSlot(0);
			return;
		}
		throw new IllegalStateException("trong tui khong co mon can cam");
	}

	/** Trên A và B, kể cả món quà còn nợ vì túi đầy. */
	int coMon(Item m) { return coMon(a(), m) + coMon(b2(), m); }

	private static int coMon(ServerPlayer p, Item m) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(m)) n += p.getInventory().getItem(i).getCount();
		return n + (SoTG.so("qua").get(p.getStringUUID()) instanceof JsonArray no ? Thu2A.tongNo(no, Qua2.soNo(p.getUUID()), BuiltInRegistries.ITEM.getKey(m).toString()) : 0);
	}

	@SuppressWarnings("unchecked")
	static boolean coNut(ServerPlayer p, String ma, String nut) throws ReflectiveOperationException {
		cc(ma).moTrang(p);
		var m = (Map<UUID, Map<String, Set<String>>>) truong(ManHinh.class, "DA_GUI").get(null);
		return m.getOrDefault(p.getUUID(), Map.of()).getOrDefault("so2.cc." + ma, Set.of()).contains(nut);
	}

	/** Vẽ trang rồi bấm một nút, đúng đường của gói nút từ máy người chơi. */
	@SuppressWarnings("unchecked")
	static void bam(ServerPlayer p, String ma, String nut) throws ReflectiveOperationException {
		cc(ma).moTrang(p);
		Method bam = ManHinh.class.getDeclaredMethod("bam", ServerPlayer.class, String.class, String.class);
		bam.setAccessible(true);
		if ((boolean) bam.invoke(null, p, "so2.cc." + ma, nut)) return;
		var m = (Map<UUID, Map<String, Set<String>>>) truong(ManHinh.class, "DA_GUI").get(null);
		throw new IllegalStateException("trang " + ma + " khong co nut " + nut + ", dang co " + new TreeSet<>(m.getOrDefault(p.getUUID(), Map.of()).getOrDefault("so2.cc." + ma, Set.of())));
	}
}
