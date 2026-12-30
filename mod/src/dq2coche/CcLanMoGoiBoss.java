package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Man;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Lần mò gọi boss: hạ quái và tìm công trình để gom manh mối; đủ thì biết chỗ hẹn và lễ vật của một boss ẩn trong vùng ấy. */
public final class CcLanMoGoiBoss implements CoChe {
	record LeVat(String mon, int so, String ten) {}

	private final Set<UUID> dang = new HashSet<>(); // người đang có trận gọi từ lần mò trong phiên này
	private KhungCoChe k;

	@Override
	public void mo(KhungCoChe k) {
		this.k = k;
		k.haQuai((p, e, s) -> {
			if (CcXuongGiaCongTheoGio.laDich(e) && e.entityTags().stream().noneMatch(t -> t.startsWith("dqboss"))) manhMoi(p, Vung.cua((ServerLevel) e.level(), e.blockPosition()), 1, false);
		});
		Noi.VAO_CONG_TRINH.add((p, ma, hop, quay, khoa) -> k.sau(1, () -> { // mỗi công trình cho một lần trong một giờ
			if (k.hoi(p, "ct." + khoa, 72000)) manhMoi(p, Vung.cua(p.level(), p.blockPosition()), k.nguyen("moi_cong_trinh", 2), true);
		}));
		k.trang("minecraft:compass", this::ve, (p, n) -> {
			if (n.startsWith("goi:")) goi(p, n.substring(4));
			k.moTrang(p);
		});
		k.moiNhip(100, s -> s.getPlayerList().getPlayers().forEach(this::tra));
		k.dongServer(dang::clear);
	}

	private void manhMoi(ServerPlayer p, String vung, int so, boolean chacChan) {
		int can = k.nguyen("can", 6);
		long co = doc(p, "mm." + vung);
		if (co >= can || boss(p, vung) == null) return;
		if (!chacChan) {
			boolean trung = Mon2.trung(p.getRandom().nextDouble(), k.so("ti_le", 0.2), doc(p, "truot"), k.nguyen("chac", 10));
			ghi(p, "truot", trung ? 0 : doc(p, "truot") + 1);
			if (!trung) return;
		}
		int them = k.tranGio(p, "mm", so, k.nguyen("tran_gio", 8));
		if (them <= 0) return;
		co = Math.min(can, co + them);
		ghi(p, "mm." + vung, co);
		if (co < can) { k.nhanh(p, "Manh mối boss ẩn " + Vung.ten(vung) + ": " + co + "/" + can, ChatFormatting.AQUA); return; }
		double goc = p.getRandom().nextDouble() * Math.PI * 2, xa = 80 + p.getRandom().nextDouble() * 80;
		ghi(p, "x." + vung, Math.round(p.getX() + Math.cos(goc) * xa));
		ghi(p, "z." + vung, Math.round(p.getZ() + Math.sin(goc) * xa));
		HoSo.ghiChu(p, k.khoa("c." + vung), chieu(p));
		Chu.chat(p, "Đủ manh mối về boss ẩn " + Vung.ten(vung) + ". Mở Sổ Thắp Đêm để xem chỗ hẹn và lễ vật.", ChatFormatting.GOLD);
	}

	private void ve(ServerPlayer p, Man man) {
		man.them(Khoi.dong("Hạ quái và tìm công trình để lần ra boss ẩn. Mang đủ lễ vật tới chỗ hẹn rồi bấm gọi, boss ngã thì lễ vật được thu."));
		String dangO = Vung.cua(p.level(), p.blockPosition());
		int can = k.nguyen("can", 6);
		for (String v : Vung.TAT) {
			long co = doc(p, "mm." + v);
			String ma = boss(p, v);
			if (ma == null || co == 0 && !v.equals(dangO)) continue;
			if (co < can) { man.them(Khoi.thanh(Vung.ten(v) + ": manh mối " + co + "/" + can, (double) co / can)); continue; }
			double dx = doc(p, "x." + v) - p.getX(), dz = doc(p, "z." + v) - p.getZ();
			String noi = HoSo.docChu(p, k.khoa("c." + v));
			String o = noi.equals(chieu(p)) ? "" : noi.endsWith("the_nether") ? " ở Hoả Ngục" : noi.endsWith("the_end") ? " ở Hư Vô" : noi.endsWith("overworld") ? " ở Thế giới thường" : " ở một thế giới khác";
			StringJoiner le = new StringJoiner(", ");
			for (LeVat l : leVat(v)) le.add(l.so() + " " + l.ten());
			man.them(Khoi.the(Json2.chu(Kho2.mot("boss", ma), "ten", ma) + " (" + Vung.ten(v) + "): chỗ hẹn" + o + " cách " + (int) Math.hypot(dx, dz)
					+ " khối hướng " + CcChuaVungSongNgoaiSan.huong(dx, dz) + ". Lễ vật: " + le).mon("minecraft:compass").nut("goi:" + v, "Gọi boss"));
		}
	}

	private void goi(ServerPlayer p, String vung) {
		if (!p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) return;
		tra(p); // trận trước đã khép mà chưa tính sổ thì tính trước, rồi mới xét manh mối
		String ma = Vung.TAT.contains(vung) ? boss(p, vung) : null;
		if (ma == null || doc(p, "mm." + vung) < k.nguyen("can", 6)) return;
		if (k.soTheGioi().has(p.getStringUUID())) { Chu.chat(p, "Boss bạn gọi trước đó vẫn còn.", ChatFormatting.YELLOW); return; }
		double xa = Math.hypot(doc(p, "x." + vung) - p.getX(), doc(p, "z." + vung) - p.getZ());
		if (!chieu(p).equals(HoSo.docChu(p, k.khoa("c." + vung)))) { Chu.chat(p, "Chỗ hẹn nằm ở một thế giới khác.", ChatFormatting.YELLOW); return; }
		if (xa > k.so("gan", 16)) { Chu.chat(p, "Còn cách chỗ hẹn " + (int) xa + " khối.", ChatFormatting.YELLOW); return; }
		for (LeVat l : leVat(vung)) if (dem(p, l, false) < l.so()) { Chu.chat(p, "Còn thiếu " + l.ten() + " để làm lễ vật.", ChatFormatting.YELLOW); return; }
		if (!Bat.co("nd.boss")) { Chu.chat(p, "Máy chủ đang đóng phần boss, lần mò của bạn vẫn còn nguyên.", ChatFormatting.YELLOW); return; }
		Vec3 cho = CcBossNhieuBacKhe.choGoi(p, 6);
		if (cho == null) { Chu.chat(p, "Trước mặt vướng quá, quay ra chỗ thoáng rồi gọi lại.", ChatFormatting.YELLOW); return; }
		MinecraftServer s = p.level().getServer();
		UUID ai = p.getUUID();
		if (!Noi.boss.goi(ma, p.level(), cho, 1, 1, null, (ha, duCong) -> Nhip2.sau(1, () -> khep(s, ai, ha)))) {
			Chu.chat(p, "Boss chưa đáp lời lúc này. Thử lại ở chỗ thoáng, xa trận khác.", ChatFormatting.YELLOW);
			return;
		}
		// lễ vật đặt xuống ngay lúc gọi, để không cất đi trước khi boss ngã được
		for (LeVat l : leVat(vung)) dem(p, l, true);
		JsonObject o = new JsonObject();
		o.addProperty("v", vung);
		k.soTheGioi().add(p.getStringUUID(), o);
		k.ghi();
		dang.add(ai);
		Chu.chat(p, "Bạn đã đặt lễ vật. Boss ngã thì lễ vật mất, boss bỏ đi thì bạn được trả lại.", ChatFormatting.GOLD);
	}

	/** Trận khép: ghi kết quả vào sổ thế giới, chạy cả khi công tắc vừa tắt; người vắng thì tính sổ lúc quay lại. */
	private void khep(MinecraftServer s, UUID ai, boolean ha) {
		if (!dang.remove(ai) || !(k.soTheGioi().get(ai.toString()) instanceof JsonObject o)) return;
		o.addProperty("ha", ha);
		k.ghi();
		ServerPlayer p = s.getPlayerList().getPlayer(ai);
		if (p != null && k.bat()) tra(p);
	}

	/** Boss ngã thì xoá manh mối và sang boss kế; boss bỏ đi hoặc server đóng giữa trận thì trả lại lễ vật. */
	private void tra(ServerPlayer p) {
		if (dang.contains(p.getUUID()) || !p.isAlive() || !(k.soTheGioi().get(p.getStringUUID()) instanceof JsonObject o)) return;
		k.soTheGioi().remove(p.getStringUUID());
		k.ghi();
		String vung = Json2.chu(o, "v", "");
		if (Json2.co(o, "ha", false)) {
			ghi(p, "mm." + vung, 0);
			ghi(p, "lan." + vung, doc(p, "lan." + vung) + 1);
			return;
		}
		for (LeVat l : leVat(vung)) k.qua(p, l.mon(), l.so());
		Chu.chat(p, "Boss không còn ở đó nữa, lễ vật được trả lại cho bạn. Manh mối vẫn còn.", ChatFormatting.GRAY);
	}

	private static String chieu(ServerPlayer p) { return p.level().dimension().identifier().toString(); }

	private long doc(ServerPlayer p, String duoi) { return HoSo.docSo(p, k.khoa(duoi)); }

	private void ghi(ServerPlayer p, String duoi, long so) { HoSo.ghiSo(p, k.khoa(duoi), so); }

	private String boss(ServerPlayer p, String vung) { return chon(Kho2.tatCa("boss"), vung, doc(p, "lan." + vung)); }

	/** Đếm món trơn (không tên riêng, không dữ liệu) trong túi; lay thì trừ luôn tối đa đúng số lễ vật. */
	private static int dem(ServerPlayer p, LeVat l, boolean lay) {
		Item m = BuiltInRegistries.ITEM.getValue(Identifier.parse(l.mon()));
		int co = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.getItem() != m || !s.getComponentsPatch().isEmpty()) continue;
			int n = lay ? Math.min(s.getCount(), l.so() - co) : s.getCount();
			if (lay) s.shrink(n);
			co += n;
		}
		return co;
	}

	/** Boss ẩn của vùng ở lượt thứ lan: lần lượt các con đã xong (không nháp), không phải hạng S; vùng chưa có thì null. */
	static String chon(Map<String, JsonObject> ds, String vung, long lan) {
		var hop = ds.keySet().stream().filter(m -> vung.equals(Json2.chu(ds.get(m), "vung", "")) && !"S".equals(Json2.chu(ds.get(m), "hang", "")) && !Json2.co(ds.get(m), "nhap", false)).sorted().toList();
		return hop.isEmpty() ? null : hop.get((int) Math.floorMod(lan, (long) hop.size()));
	}

	static List<LeVat> leVat(String vung) {
		String ds = switch (vung) {
			case "bai_trieu" -> "kelp:16:tảo bẹ,clay_ball:12:cục đất sét"; case "bien_sau" -> "cod:8:cá tuyết sống,ink_sac:6:túi mực";
			case "long_dat" -> "raw_iron:8:sắt thô,torch:16:đuốc"; case "nether" -> "blaze_rod:4:que quỷ lửa,gold_ingot:6:thỏi vàng";
			case "nui_bang" -> "snowball:16:cầu tuyết,leather:6:miếng da"; case "rung_dam" -> "slime_ball:6:cục nhớt,brown_mushroom:8:nấm nâu";
			case "sa_mac" -> "bone:8:khúc xương,gold_ingot:4:thỏi vàng"; case "san_chuong" -> "copper_ingot:12:thỏi đồng,gold_ingot:4:thỏi vàng";
			case "the_end" -> "ender_pearl:4:ngọc ender,chorus_fruit:8:quả chorus"; case "bau_troi" -> "feather:12:lông vũ,copper_ingot:8:thỏi đồng";
			case "co_may" -> "redstone:16:bột đá đỏ,iron_ingot:6:thỏi sắt"; case "nghia_dia" -> "rotten_flesh:16:thịt thối,bone:8:khúc xương";
			default -> "cobblestone:32:đá cuội,iron_ingot:4:thỏi sắt";
		};
		return Arrays.stream(ds.split(",")).map(x -> x.split(":")).map(x -> new LeVat("minecraft:" + x[0], Integer.parseInt(x[1]), x[2])).toList();
	}
}
