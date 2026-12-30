package dq2nen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.loi.Json2;
import dqchung.HoSo;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Mọi phần thưởng của 2.0 đi qua đây, để không bao giờ mất quà vì túi đầy, vì người ấy đã thoát hay đang nằm ở màn hình chết: chưa trao được thì
 * ghi nợ vào sổ thế giới "qua" và trao khi người đó nhận được. Mã quà: "nl:&lt;nguyên liệu&gt;", "minecraft:&lt;món&gt;", hoặc mã món 2.0.
 *
 * Túi đồ và sổ là hai tệp ghi vào hai lúc khác nhau. Trả một món nợ thì để lại dấu (id của món nợ) trong hồ sơ, cùng tệp với túi; dòng nợ chỉ bỏ khỏi sổ
 * khi tệp người chơi được ghi. Server chết giữa chừng thì lần sau thấy dấu là biết đã trả rồi, không trả hai lần cũng không mất.
 */
public final class Qua2 {
	private static final int O_TUI = 36;
	/** traoNgay: mã không dựng được món. */
	private static final int KHONG_DUNG = -1;
	private static final String DAU = "qua2";
	private static int dem;
	/** id các món nợ đã trao trong phiên này mà tệp người chơi chưa ghi. */
	private static final Set<String> DA_TRA = new HashSet<>();
	/** Mã đã báo lỗi, để một món nợ hỏng không ghi log mỗi 5 giây. */
	private static final Set<String> DA_BAO = new HashSet<>();

	/** Dấu "đã trả" trong hồ sơ của một người. */
	interface Dau {
		boolean co(String id);

		void ghi(String id);

		void bo(String id);
	}

	private Qua2() {}

	static void dangKy() {
		// BEFORE_SAVE chạy ngay sau khi game ghi tệp của mọi người; LEAVE chạy ngay trước khi ghi tệp của người thoát
		ServerLifecycleEvents.BEFORE_SAVE.register((s, flush, force) -> s.getPlayerList().getPlayers().forEach(Qua2::daLuu));
		ServerPlayerEvents.LEAVE.register(Qua2::daLuu);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			DA_TRA.clear();
			DA_BAO.clear();
		});
	}

	/** bac chỉ có nghĩa với món 2.0; 0 là lấy bậc trong tệp. */
	public static void trao(MinecraftServer s, UUID ai, String ma, int bac, int so, String lyDo) {
		if (so <= 0) return;
		String ly = lyDo == null ? "" : lyDo;
		if (ma == null || ma.isBlank()) {
			baoMotLan("|" + ly, "qua khong co ma, bo qua (" + ly + ")", null);
			return;
		}
		ServerPlayer p = s.getPlayerList().getPlayer(ai);
		int duoc = 0;
		if (p != null && nhanDuoc(p, ma)) {
			try {
				duoc = traoNgay(p, ma, bac, so, ly);
			} catch (RuntimeException e) {
				baoMotLan(ma, "trao qua " + ma + " loi (" + ly + "), giu lai thanh no", e);
				duoc = KHONG_DUNG;
			}
			if (duoc >= so) return;
		}
		JsonObject sach = SoTG.so("qua");
		if (!(sach.get(ai.toString()) instanceof JsonArray)) sach.add(ai.toString(), new JsonArray());
		sach.getAsJsonArray(ai.toString()).add(muc(ma, bac, so - Math.max(0, duoc), ly));
		SoTG.ghi("qua");
		if (p == null || p.hasDisconnected()) return;
		Chu.chat(p, !nhanDuoc(p, ma) ? "Quà (" + ly + ") được giữ lại, hồi sinh xong là nhận."
			: duoc == KHONG_DUNG ? "Quà (" + ly + ") đang được giữ lại vì món này chưa dựng được, quản trị sửa xong là bạn nhận."
			: "Túi đầy nên quà (" + ly + ") được giữ lại, dọn vài ô là nhận.", ChatFormatting.YELLOW);
	}

	/** Món 2.0 trao qua đây lấy bậc ghi trong tệp của nó. */
	public static void trao(ServerPlayer p, String ma, int so, String lyDo) {
		trao(p.level().getServer(), p.getUUID(), ma, 0, so, lyDo);
	}

	private static JsonObject muc(String ma, int bac, int so, String ly) {
		JsonObject o = new JsonObject();
		o.addProperty("id", idMoi());
		o.addProperty("ma", ma);
		o.addProperty("bac", bac);
		o.addProperty("so", so);
		o.addProperty("ly", ly);
		return o;
	}

	private static String idMoi() {
		return UUID.randomUUID().toString().replace("-", "");
	}

	/** Người đang chết thì túi sắp bị bỏ (keepInventory tắt); nguyên liệu nằm trong hồ sơ nên vẫn nhận được. Người đang thoát thì để thành nợ. */
	private static boolean nhanDuoc(ServerPlayer p, String ma) {
		return !p.hasDisconnected() && (ma.startsWith("nl:") || p.isAlive() && !p.isRemoved());
	}

	/** Số đã trao: đủ so, 0 khi hết chỗ, một phần khi so lớn hơn cả túi chứa nổi, KHONG_DUNG khi mã sai hoặc hệ của món đang tắt (giữ nợ, sửa xong là trao được). */
	private static int traoNgay(ServerPlayer p, String ma, int bac, int so, String lyDo) {
		if (ma.startsWith("nl:")) {
			String nl = ma.substring(3), ten = NguyenLieu.ten(nl);
			NguyenLieu.cong(p, nl, so);
			bao(p, "+" + so + " " + ten + " (" + lyDo + ")", ChatFormatting.AQUA);
			return so;
		}
		ItemStack mon = dung(p, ma, bac);
		if (mon.isEmpty()) {
			baoMotLan(ma, "qua khong dung duoc: " + ma + " (" + lyDo + "), giu no", null);
			return KHONG_DUNG;
		}
		int toi = mon.getMaxStackSize(), oTrong = 0;
		for (int i = 0; i < O_TUI; i++) if (p.getInventory().getItem(i).isEmpty()) oTrong++;
		int duoc = phan(oTrong, toi, so);
		if (duoc == 0) return 0;
		String ten = Mon2.ten(mon);
		// dựng đủ rồi mới bỏ vào túi: lỗi giữa chừng thì chưa cái nào được trao, ghi nợ cả phần mà không trao hai lần
		List<ItemStack> ds = new ArrayList<>();
		for (int con = duoc; con > 0;) {
			// món 2.0 mỗi cái một số seri: chép ra thì bản thừa bị coi là đồ nhân đôi
			ItemStack mot = !ds.isEmpty() && ma.indexOf(':') < 0 ? dung(p, ma, bac) : mon.copyWithCount(Math.min(toi, con));
			if (mot.isEmpty()) {
				baoMotLan(ma, "qua khong dung duoc: " + ma + " (" + lyDo + "), giu no", null);
				return KHONG_DUNG;
			}
			con -= mot.getCount();
			ds.add(mot);
		}
		ds.forEach(p.getInventory()::add);
		bao(p, "Nhận " + (duoc > 1 ? duoc + " " : "") + ten + " (" + lyDo + ")", ChatFormatting.GREEN);
		return duoc;
	}

	private static ItemStack dung(ServerPlayer p, String ma, int bac) {
		if (ma.indexOf(':') < 0) return Noi.mon.tao(ma, bac, p.registryAccess());
		Identifier id = Identifier.tryParse(ma);
		return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(id));
	}

	/** Đủ chỗ thì trao hết; chưa đủ thì đợi (0), trừ khi so nhiều hơn cả một túi trống chứa nổi: khi ấy có bao nhiêu ô trao bấy nhiêu. */
	static int phan(int oTrong, int toi, int so) {
		if ((long) oTrong * toi >= so) return so;
		return (long) O_TUI * toi < so ? oTrong * toi : 0;
	}

	/** Món đã vào túi rồi thì lỗi lúc báo tin không được làm nó bị trao lại. */
	private static void bao(ServerPlayer p, String chu, ChatFormatting mau) {
		try {
			Chu.chat(p, chu, mau);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[2.0] khong bao duoc tin nhan qua", e);
		}
	}

	private static void baoMotLan(String khoa, String chu, RuntimeException e) {
		if (DA_BAO.add(khoa)) Khoi2.LOG.error("[2.0] {}", chu, e);
	}

	/** Mỗi 5 giây thử trả nợ một lượt cho người đang chơi. */
	static void nhip(MinecraftServer s) {
		if (++dem % 100 != 0) return;
		JsonObject sach = SoTG.so("qua");
		if (sach.isEmpty()) return;
		for (ServerPlayer p : List.copyOf(s.getPlayerList().getPlayers())) {
			String ai = p.getUUID().toString();
			if (!(sach.get(ai) instanceof JsonArray no)) continue;
			boolean doi = traSo(no, dau(p), o -> {
				String ma = Json2.chu(o, "ma", "");
				return nhanDuoc(p, ma) ? traoNgay(p, ma, Json2.nguyen(o, "bac", 1), Json2.nguyen(o, "so", 1), Json2.chu(o, "ly", "")) : 0;
			});
			if (no.isEmpty()) sach.remove(ai);
			if (doi) SoTG.ghi("qua");
		}
	}

	/**
	 * Trả một lượt sổ nợ của một người; trao nhận một mục, trả số đã trao. Mục đã trả còn nằm lại (id vào DA_TRA, dấu vào hồ sơ) tới daLuu. Mục có dấu từ
	 * phiên trước là đã trả rồi: bỏ luôn. Mục lỗi được giữ và không cản mục khác. Trả true khi sổ đổi.
	 */
	static boolean traSo(JsonArray no, Dau dau, ToIntFunction<JsonObject> trao) {
		boolean doi = false;
		for (int i = 0; i < no.size(); i++) {
			var e = no.get(i);
			try {
				JsonObject o = e.getAsJsonObject();
				String id = Json2.chu(o, "id", "");
				if (DA_TRA.contains(id)) continue;
				if (!id.isEmpty() && dau.co(id)) {
					no.remove(i--);
					dau.bo(id);
					doi = true;
					continue;
				}
				int so = Json2.nguyen(o, "so", 1), duoc = trao.applyAsInt(o);
				if (duoc <= 0) continue;
				if (id.isEmpty()) o.addProperty("id", id = idMoi());
				DA_TRA.add(id);
				dau.ghi(id);
				doi = true;
				if (duoc < so) {
					JsonObject con = o.deepCopy();
					con.addProperty("id", idMoi());
					con.addProperty("so", so - duoc);
					o.addProperty("so", duoc);
					no.add(con);
				}
			} catch (RuntimeException x) {
				baoMotLan("muc|" + e, "mon no qua hong, giu lai: " + e, x);
			}
		}
		return doi;
	}

	/** Tệp người chơi vừa ghi (hoặc sắp ghi, lúc thoát): bỏ các mục đã trả cùng dấu của chúng. */
	private static void daLuu(ServerPlayer p) {
		if (DA_TRA.isEmpty() || !(SoTG.so("qua").get(p.getUUID().toString()) instanceof JsonArray no) || !boDaTra(no, dau(p))) return;
		if (no.isEmpty()) SoTG.so("qua").remove(p.getUUID().toString());
		SoTG.ghi("qua");
	}

	static boolean boDaTra(JsonArray no, Dau dau) {
		boolean doi = false;
		for (int i = no.size() - 1; i >= 0; i--) {
			String id = idCua(no, i);
			if (!DA_TRA.remove(id)) continue;
			no.remove(i);
			dau.bo(id);
			doi = true;
		}
		return doi;
	}

	private static String idCua(JsonArray no, int i) {
		return no.get(i) instanceof JsonObject o && o.get("id") instanceof com.google.gson.JsonPrimitive x ? x.getAsString() : "";
	}

	private static Dau dau(ServerPlayer p) {
		return new Dau() {
			private CompoundTag cay() {
				return HoSo.nhanh(p, DAU);
			}

			@Override
			public boolean co(String id) {
				return cay().contains(id);
			}

			@Override
			public void ghi(String id) {
				cay().putBoolean(id, true);
			}

			@Override
			public void bo(String id) {
				cay().remove(id);
			}
		};
	}

	public static int soNo(UUID ai) {
		if (!(SoTG.so("qua").get(ai.toString()) instanceof JsonArray a)) return 0;
		int n = 0;
		for (int i = 0; i < a.size(); i++) if (!DA_TRA.contains(idCua(a, i))) n++;
		return n;
	}
}
