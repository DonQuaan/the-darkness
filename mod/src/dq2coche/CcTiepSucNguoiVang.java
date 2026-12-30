package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhoiTam;
import dq2nen.KhungCoChe;
import dq2nen.NguyenLieu;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.Khoi;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Tiếp sức người vắng. Sổ thế giới: dem (số gói đã tạo), goi [{n, u, t, k: "vl"|"cs", so}], cho {uuid: Tro Canh phần chia đang chờ}. */
public final class CcTiepSucNguoiVang implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int vatLieu = k.nguyen("vat_lieu", 16), congSu = k.nguyen("cong_su", 12), chia = k.nguyen("chia", 3), toiDa = k.nguyen("toi_da", 3);
		int nhanGio = k.nguyen("nhan_gio", 2), chiaGio = k.nguyen("chia_gio", 12), giay = k.nguyen("giay", 180);
		k.vao(p -> {
			if (Json2.nguyen(So.cho(k), p.getUUID().toString(), 0) > 0) Chu.chat(p, "Đội đã dùng gói tiếp sức của bạn lúc bạn vắng. Mở trang " + k.ten() + " trong Sổ Thắp Đêm để nhận phần chia.", ChatFormatting.GOLD);
			long co = So.thay(k, p).stream().filter(g -> !So.cua(g, p)).count();
			if (co > 0) Chu.chat(p, "Có " + co + " gói tiếp sức do người vắng để lại trong Sổ Thắp Đêm.", ChatFormatting.AQUA);
		});
		k.trang("minecraft:chest", (p, m) -> {
			int cho = Json2.nguyen(So.cho(k), p.getUUID().toString(), 0);
			m.them(Khoi.dong("Để lại Tro Canh cho đội dùng khi bạn đã thoát. Mỗi gói được dùng thì bạn được chia " + chia + " Tro Canh. Rút lại gói chưa ai dùng thì được trả đủ."))
				.them(Khoi.dong("Gói công sự dựng ba cọc đá chắn trước mặt người dùng, thêm máu giáp và giảm sát thương cho họ trong " + giay + " giây."))
				.them(Khoi.the("Bạn có " + NguyenLieu.co(p, "tro_canh") + " Tro Canh. Đang gửi " + So.demCua(So.goi(k), p.getUUID().toString()) + "/" + toiDa + " gói, chờ nhận " + cho + " Tro Canh.").mau("gold"));
			for (JsonObject g : So.thay(k, p)) m.them(Khoi.muc(g.get("t").getAsString() + ": gói " + (g.get("k").getAsString().equals("cs") ? "công sự" : g.get("so").getAsInt() + " Tro Canh"))
				.mon("minecraft:chest").nut((So.cua(g, p) ? "rut:" : "nhan:") + g.get("n").getAsInt(), So.cua(g, p) ? "Rút lại" : "Dùng"));
			m.nut("gui:vl", "Gửi " + vatLieu + " Tro Canh").nut("gui:cs", "Gửi gói công sự (" + congSu + " Tro Canh)");
			if (cho > 0) m.nut("chia", "Nhận phần chia");
		}, (p, nut) -> {
			if (Guc.dangGuc(p)) return;
			if (nut.equals("gui:vl")) gui(k, p, "vl", vatLieu, toiDa);
			else if (nut.equals("gui:cs")) gui(k, p, "cs", congSu, toiDa);
			else if (nut.equals("chia")) nhanChia(k, p, chiaGio);
			else if (nut.matches("(rut|nhan):[0-9]{1,9}")) dung(k, p, nut.startsWith("rut"), Integer.parseInt(nut.substring(nut.indexOf(':') + 1)), chia, nhanGio, giay);
			k.moTrang(p);
		});
	}

	private static void gui(KhungCoChe k, ServerPlayer p, String loai, int gia, int toiDa) {
		if (So.demCua(So.goi(k), p.getUUID().toString()) >= toiDa) Chu.nhanh(p, "Bạn đã gửi đủ " + toiDa + " gói, chờ đội dùng bớt.", ChatFormatting.YELLOW);
		else if (!NguyenLieu.tru(p, Map.of("tro_canh", (long) gia))) Chu.nhanh(p, "Chưa đủ " + gia + " Tro Canh.", ChatFormatting.YELLOW);
		else {
			JsonObject g = new JsonObject();
			int n = Json2.nguyen(k.soTheGioi(), "dem", 0) + 1;
			k.soTheGioi().addProperty("dem", n);
			g.addProperty("n", n);
			g.addProperty("u", p.getUUID().toString());
			g.addProperty("t", p.getGameProfile().name());
			g.addProperty("k", loai);
			g.addProperty("so", gia);
			So.goi(k).add(g);
			k.ghi();
			Chu.nhanh(p, "Đã để gói lại cho đội.", ChatFormatting.GREEN);
		}
	}

	private static void nhanChia(KhungCoChe k, ServerPlayer p, int chiaGio) {
		int con = Json2.nguyen(So.cho(k), p.getUUID().toString(), 0), duoc = k.tranGio(p, "chia", con, chiaGio);
		if (duoc > 0) {
			So.cho(k).addProperty(p.getUUID().toString(), con - duoc);
			k.ghi();
			k.qua(p, "nl:tro_canh", duoc);
		} else if (con > 0) Chu.nhanh(p, "Giờ chơi này nhận đủ phần chia rồi, phần còn lại vẫn giữ cho bạn.", ChatFormatting.YELLOW);
	}

	/** Rút gói của mình hoặc dùng gói người vắng: bớt khỏi sổ và trao trong cùng một tick. */
	private static void dung(KhungCoChe k, ServerPlayer p, boolean rut, int n, int chia, int nhanGio, int giay) {
		int i = So.viTri(So.goi(k), n);
		JsonObject g = i < 0 ? null : So.goi(k).get(i).getAsJsonObject();
		if (g == null || rut != So.cua(g, p) || !rut && So.lyDoKhongNhan(false, So.dangChoi(p, g)) != null) {
			Chu.nhanh(p, "Gói này không còn dùng được.", ChatFormatting.YELLOW);
			return;
		}
		if (!rut && k.tranGio(p, "nhan", 1, nhanGio) == 0) {
			Chu.nhanh(p, "Giờ chơi này bạn đã dùng đủ " + nhanGio + " gói, để phần cho người khác.", ChatFormatting.YELLOW);
			return;
		}
		if (!rut) So.cho(k).addProperty(g.get("u").getAsString(), Json2.nguyen(So.cho(k), g.get("u").getAsString(), 0) + chia);
		So.goi(k).remove(i);
		k.ghi();
		int coc = 0;
		if (rut || g.get("k").getAsString().equals("vl")) NguyenLieu.cong(p, "tro_canh", g.get("so").getAsInt());
		else {
			coc = Coc.dung(p, giay * 20);
			p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, giay * 20, 1));
			p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, giay * 20, 0));
		}
		String them = rut || g.get("k").getAsString().equals("vl") ? "" : coc > 0 ? " Cọc đá đã dựng trước mặt bạn." : " Chỗ này chật nên không dựng được cọc, bạn vẫn có máu giáp.";
		Chu.chat(p, rut ? "Đã rút gói về, trả đủ Tro Canh." : "Đã dùng gói tiếp sức của " + g.get("t").getAsString() + "." + them, ChatFormatting.GREEN);
	}

	/** Ba cọc đá tạm trước mặt: tường đá cuội cao hơn một khối nên quái không nhảy qua, không phải khối đặc nên không làm ai ngạt. */
	static final class Coc {
		/** Ô lệch {x, z} của ba cọc, cách người hai ô theo hướng nhìn (x, z). */
		static int[][] o(int x, int z) {
			return new int[][] {{2 * x + z, 2 * z - x}, {2 * x, 2 * z}, {2 * x - z, 2 * z + x}};
		}

		static int dung(ServerPlayer p, int tick) {
			Direction h = p.getDirection();
			int so = 0;
			for (int[] d : o(h.getStepX(), h.getStepZ())) {
				BlockPos cho = p.blockPosition().offset(d[0], 0, d[1]);
				if (dat(p, cho, tick) || dat(p, cho.above(), tick)) so++;
			}
			return so;
		}

		private static boolean dat(ServerPlayer p, BlockPos cho, int tick) {
			return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(cho)).isEmpty()
				&& KhoiTam.dat(p.level(), cho, Blocks.COBBLESTONE_WALL.defaultBlockState(), tick, p.getUUID());
		}
	}

	/** Đọc sổ gói tiếp sức và luật ai dùng được. */
	static final class So {
		/** Gói người này thấy được: của mình (xếp trước) và của người đang vắng, tối đa 24 để vừa một màn. */
		static List<JsonObject> thay(KhungCoChe k, ServerPlayer p) {
			return goi(k).asList().stream().map(JsonElement::getAsJsonObject).filter(g -> cua(g, p) || lyDoKhongNhan(false, dangChoi(p, g)) == null)
				.sorted(Comparator.comparing((JsonObject g) -> !cua(g, p))).limit(24).toList();
		}

		static boolean cua(JsonObject g, ServerPlayer p) {
			return g.get("u").getAsString().equals(p.getUUID().toString());
		}

		static boolean dangChoi(ServerPlayer p, JsonObject g) {
			return p.level().getServer().getPlayerList().getPlayer(UUID.fromString(g.get("u").getAsString())) != null;
		}

		static JsonArray goi(KhungCoChe k) {
			if (!k.soTheGioi().has("goi")) k.soTheGioi().add("goi", new JsonArray());
			return k.soTheGioi().getAsJsonArray("goi");
		}

		static JsonObject cho(KhungCoChe k) {
			if (!k.soTheGioi().has("cho")) k.soTheGioi().add("cho", new JsonObject());
			return k.soTheGioi().getAsJsonObject("cho");
		}

		static int demCua(JsonArray goi, String uuid) {
			return (int) goi.asList().stream().filter(e -> e.getAsJsonObject().get("u").getAsString().equals(uuid)).count();
		}

		static int viTri(JsonArray goi, int n) {
			for (int i = 0; i < goi.size(); i++) if (goi.get(i).getAsJsonObject().get("n").getAsInt() == n) return i;
			return -1;
		}

		/** null khi dùng được: gói không phải của mình và chủ gói đang vắng. */
		static String lyDoKhongNhan(boolean cuaMinh, boolean chuDangChoi) {
			if (cuaMinh) return "Đây là gói của bạn.";
			return chuDangChoi ? "Chủ gói đang chơi, chỉ dùng được khi họ vắng." : null;
		}
	}
}
