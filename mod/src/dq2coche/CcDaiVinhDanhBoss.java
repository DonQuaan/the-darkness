package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Kho2;
import dq2nen.LopDon;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dqboss.BossApi;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.Nut;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/**
 * Đài vinh danh: một khối vàng ở căn cứ, treo ấn boss đã hạ. Ấn mang phúc theo hệ của boss; cả nhóm hưởng đúng một phúc đang thắp,
 * treo càng nhiều ấn thì phúc ấy càng mạnh (có trần). Sổ thế giới: o, w (chỗ đặt đài), an {mã boss: đã treo chưa}, chon (ấn đang thắp).
 */
public final class CcDaiVinhDanhBoss implements CoChe {
	private String he = "";
	private double suc;

	@Override
	public void mo(KhungCoChe k) {
		double hoi = k.so("hoi", 15);
		k.dongServer(() -> he = "");
		k.lopDon(d -> LuatDai.PHUC.get(he) instanceof LuatDai.Phuc f ? LuatDai.heSo(f.danh(), d.nguoiDanh(), f.khi().test(d), suc) : 1);
		k.haQuai((p, e, s) -> {
			if (he.equals("huyet") && e instanceof Enemy && !Guc.dangGuc(p) && k.hoi(p, "huyet", 60)) p.heal((float) (suc * hoi));
		});
		k.moiNguoi(160, p -> {
			if (he.isEmpty()) tinh(k);
			if (canhDai(k, p) && !p.level().getBlockState(cho(k)).is(Blocks.GOLD_BLOCK)) { // đài bị phá, ấn vẫn còn trong sổ
				k.soTheGioi().remove("o");
				k.ghi();
				k.nhanh(p, "Khối vàng của đài mất rồi, phúc tắt. Ấn còn nguyên: đặt khối khác, cúi người bấm vào là dùng tiếp.", ChatFormatting.YELLOW);
			}
			if (!k.soTheGioi().has("o")) he = "";
			if (he.equals("quang") && !Guc.dangGuc(p) && Nhip2.tuGiaoChien(p) >= 600) p.heal((float) (suc * hoi));
		});
		k.bossHa((s, ma, cong, dau, raid) -> {
			if (raid || cong.isEmpty() || an(k).has(ma)) return;
			an(k).addProperty(ma, false);
			k.ghi();
			for (UUID u : cong) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) Chu.chat(p, "Có ấn mới: " + LuatDai.ten(ma) + ". Về đài vinh danh treo lên để cả nhóm hưởng phúc.", ChatFormatting.GOLD);
		});
		k.dungKhoi((p, tay, hit) -> {
			if (tay != InteractionHand.MAIN_HAND || !p.isCrouching() || !p.getMainHandItem().isEmpty() || Guc.dangGuc(p) || !p.level().getBlockState(hit.getBlockPos()).is(Blocks.GOLD_BLOCK)) return InteractionResult.PASS;
			k.soTheGioi().addProperty("o", hit.getBlockPos().asLong());
			k.soTheGioi().addProperty("w", p.level().dimension().identifier().toString());
			tinh(k);
			k.ghi();
			k.nhanh(p, "Đài vinh danh của cả nhóm ở đây.", ChatFormatting.GOLD);
			k.moTrang(p);
			return InteractionResult.SUCCESS;
		});
		k.trang("minecraft:gold_block", (p, m) -> ve(k, p, m), (p, nut) -> {
			String[] x = nut.split(":", 2);
			if (x[0].equals("tu")) k.nho(p, "tu", () -> new int[1])[0] = Integer.parseInt(x[1]);
			else if (canhDai(k, p) && !Guc.dangGuc(p) && an(k).has(x[1])) {
				if (x[0].equals("treo")) an(k).addProperty(x[1], true);
				else if (Json2.co(an(k), x[1], false) && k.hoi(p, "thap", k.nguyen("doi", 6000))) {
					k.soTheGioi().addProperty("chon", x[1]);
					for (ServerPlayer q : p.level().getServer().getPlayerList().getPlayers()) Chu.nhanh(q, p.getGameProfile().name() + " thắp ấn " + LuatDai.ten(x[1]) + ": " + LuatDai.PHUC.get(LuatDai.heCua(x[1])).y() + ".", ChatFormatting.GOLD);
				}
				tinh(k);
				k.ghi();
			}
			k.moTrang(p);
		});
	}

	private void ve(KhungCoChe k, ServerPlayer p, Man m) {
		for (var t : BossApi.danhSach()) if (!an(k).has(t.ma()) && BossApi.daHa(t.ma(), p.getUUID())) an(k).addProperty(t.ma(), false); // hạ từ trước khi có đài
		for (String ma : Kho2.tatCa("boss").keySet()) if (!an(k).has(ma) && CcKyUcTranDanh.daHa(p, ma)) an(k).addProperty(ma, false);
		List<String> ds = new ArrayList<>(an(k).keySet());
		boolean gan = canhDai(k, p);
		int tu = Math.clamp(k.nho(p, "tu", () -> new int[1])[0], 0, Math.max(0, ds.size() - 1)), con = k.conHoi(p, "thap") / 20;
		m.them(Khoi.the(cho(k) == null ? "Chưa có đài. Đặt một khối vàng ở căn cứ, cúi người rồi bấm chuột phải vào nó bằng tay không."
			: "Đài ở " + cho(k).toShortString() + (gan ? "." : ". Về đứng cạnh đài mới treo và đổi được.")).mon("minecraft:gold_block").mau("gold"));
		m.them(Khoi.dong(he.isEmpty() ? "Chưa thắp ấn nào." : "Cả nhóm đang có: " + LuatDai.PHUC.get(he).y() + ", sức " + Math.round(suc * 100) + " %. Treo thêm ấn thì mạnh thêm."));
		if (ds.isEmpty()) m.them(Khoi.dong("Chưa có ấn. Hạ một boss là có ấn của nó."));
		if (con > 0) m.them(Khoi.dong("Bạn thắp ấn khác được sau " + con + " giây.").mau("gray"));
		for (String ma : ds.subList(tu, Math.min(ds.size(), tu + 24))) {
			boolean treo = Json2.co(an(k), ma, false);
			m.them(Khoi.muc(LuatDai.ten(ma) + ": " + LuatDai.PHUC.get(LuatDai.heCua(ma)).y()).mon(treo ? "minecraft:gold_ingot" : "minecraft:paper").nut(new Nut((treo ? "thap:" : "treo:") + ma, treo ? "Thắp" : "Treo", !gan || treo && con > 0)));
		}
		if (tu > 0) m.nut("tu:" + Math.max(0, tu - 24), "Trang trước");
		if (tu + 24 < ds.size()) m.nut("tu:" + (tu + 24), "Trang sau");
	}

	private void tinh(KhungCoChe k) {
		String chon = Json2.chu(k.soTheGioi(), "chon", "");
		he = cho(k) != null && Json2.co(an(k), chon, false) ? LuatDai.heCua(chon) : "";
		suc = LuatDai.suc(k.so("goc", 0.04), k.so("them", 0.005), k.so("tran", 0.09), (int) an(k).entrySet().stream().filter(e -> e.getValue().getAsBoolean()).count());
	}

	private static @Nullable BlockPos cho(KhungCoChe k) {
		return k.soTheGioi().has("o") ? BlockPos.of(k.soTheGioi().get("o").getAsLong()) : null;
	}

	private static JsonObject an(KhungCoChe k) {
		if (!k.soTheGioi().has("an")) k.soTheGioi().add("an", new JsonObject());
		return k.soTheGioi().getAsJsonObject("an");
	}

	private static boolean canhDai(KhungCoChe k, ServerPlayer p) {
		return cho(k) != null && p.level().dimension().identifier().toString().equals(Json2.chu(k.soTheGioi(), "w", "")) && p.blockPosition().closerThan(cho(k), 12);
	}

	/** Luật của đài: phúc theo hệ của ấn, sức theo số ấn đang treo. */
	static final class LuatDai {
		/** y: chữ cho người chơi; danh: phúc cộng cho đòn mình đánh (không thì bớt đòn mình chịu); khi: thế phải đứng đúng. */
		record Phuc(String y, boolean danh, Predicate<LopDon.Don> khi) {}

		static final Map<String, Phuc> PHUC = Map.of(
			"tro", new Phuc("đánh kẻ đang cháy đau hơn", true, d -> d.doi().isOnFire()),
			"loi", new Phuc("đang chạy nước rút thì đánh đau hơn", true, d -> d.nguoi().isSprinting()),
			"trieu", new Phuc("người đang ướt thì đánh đau hơn", true, d -> d.nguoi().isInWaterOrRain()),
			"gai", new Phuc("cúi người thì chịu đòn nhẹ hơn", false, d -> d.nguoi().isCrouching()),
			"tich", new Phuc("máu còn trên chín phần mười thì chịu đòn nhẹ hơn", false, d -> d.nguoi().getHealth() > d.nguoi().getMaxHealth() * 0.9),
			"suong", new Phuc("máu dưới bốn phần mười thì chịu đòn nhẹ hơn", false, d -> d.nguoi().getHealth() < d.nguoi().getMaxHealth() * 0.4),
			"quang", new Phuc("ngoài giao chiến tự hồi máu", false, d -> false),
			"huyet", new Phuc("hạ quái thì hồi máu", false, d -> false));

		static String heCua(String ma) {
			JsonObject b = Kho2.mot("boss", ma);
			return heAn(b == null ? "" : Json2.chu(b, "he", ""), ma);
		}

		/** Tên boss, đời đầu hay từ dữ liệu đều được. */
		static String ten(String ma) {
			JsonObject b = Kho2.mot("boss", ma);
			var t = b == null ? BossApi.thongTin(ma) : null;
			return b != null ? Json2.chu(b, "ten", ma) : t != null ? t.ten() : ma;
		}

		/** Hệ của ấn; boss đời đầu không ghi hệ thì suy từ mã, lần nào hỏi cũng ra như nhau. */
		static String heAn(String heBoss, String ma) {
			List<String> ds = List.of("tro", "suong", "loi", "trieu", "gai", "huyet", "tich", "quang");
			return ds.contains(heBoss) ? heBoss : ds.get(Math.floorMod(ma.hashCode(), ds.size()));
		}

		/** Sức của phúc: goc cho ấn đầu, mỗi ấn treo thêm cộng them, không quá tran. */
		static double suc(double goc, double them, double tran, int soAn) {
			return soAn <= 0 ? 0 : Math.min(tran, goc + them * (soAn - 1));
		}

		/** Hệ số nhân của một đòn: phúc loại đánh chỉ ăn khi mình đánh, phúc loại chịu chỉ ăn khi mình chịu, và phải đứng đúng thế. */
		static double heSo(boolean phucDanh, boolean nguoiDanh, boolean dungThe, double suc) {
			return !dungThe || phucDanh != nguoiDanh ? 1 : nguoiDanh ? 1 + suc : 1 - suc;
		}
	}
}
