package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Vung;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Lạnh nóng theo biome (CC-101): núi tuyết và sa mạc lúc trưa đòi đúng đồ hoặc đúng món, đổi lại rơi vật liệu riêng. */
public final class CcLanhNongTheoBiome implements CoChe {
	private static final Item[] MON_AM = {Items.MUSHROOM_STEW, Items.RABBIT_STEW, Items.BEETROOT_SOUP, Items.SUSPICIOUS_STEW};
	private static final Item[] MON_MAT = {Items.MELON_SLICE, Items.APPLE, Items.SWEET_BERRIES, Items.GLOW_BERRIES};

	/** am, mat: số lần đã ăn lúc xem gần nhất; denAm, denMat: tick còn no; tu: tick bắt đầu chịu khắc nghiệt, 0 là đang ổn. */
	private static final class Tt {
		int am, mat, denAm, denMat, tu;
		Tt(ServerPlayer p) { am = daAn(p, MON_AM); mat = daAn(p, MON_MAT); }
	}

	@Override
	public void mo(KhungCoChe k) {
		int cho = k.nguyen("cho_tick", 200), no = k.nguyen("no_tick", 3600), chac = k.nguyen("chac", 6), tran = k.nguyen("tran_gio", 16);
		double tiLe = k.so("ti_le", 0.25);
		String monLanh = k.chu("mon_lanh", "minecraft:blue_ice"), monNong = k.chu("mon_nong", "minecraft:gold_nugget"), truotKhoa = Mon2.khoa(k.khoa("truot"));
		k.moiNguoi(40, p -> {
			Tt t = trangThai(k, p, no);
			String loai = loaiTai(p);
			if (loai.isEmpty() || !p.level().canSeeSky(p.blockPosition()) || Guc.dangGuc(p) || anToan(loai, p, t)) {
				t.tu = 0;
				return;
			}
			if (t.tu == 0) {
				t.tu = Nhip2.tick();
				if (k.hoi(p, "bao_" + loai, 2400)) Chu.chat(p, TroLanhNong.canGi(loai), ChatFormatting.YELLOW);
			} else if (Nhip2.tick() - t.tu >= cho) {
				p.addEffect(new MobEffectInstance(loai.equals("lanh") ? MobEffects.SLOWNESS : MobEffects.WEAKNESS, 80, 0));
				k.nhanh(p, loai.equals("lanh") ? "Bạn đang lạnh cóng." : "Bạn đang say nắng.", ChatFormatting.RED);
			}
		});
		k.haQuai((p, e, nguon) -> {
			String loai = loaiTai(p);
			if (loai.isEmpty() || !CcXuongGiaCongTheoGio.laDich(e) || Guc.dangGuc(p) || !anToan(loai, p, trangThai(k, p, no))) return;
			long truot = HoSo.docSo(p, truotKhoa);
			boolean trung = Mon2.trung(p.getRandom().nextDouble(), tiLe, truot, chac);
			HoSo.ghiSo(p, truotKhoa, trung ? 0 : truot + 1);
			if (!trung) return;
			int so = k.tranGio(p, "vatlieu", loai.equals("lanh") ? 1 : 3, tran);
			if (so > 0) k.qua(p, loai.equals("lanh") ? monLanh : monNong, so);
			else k.nhanh(p, "Giờ chơi này bạn đã đủ vật liệu vùng.", ChatFormatting.GRAY);
		});
		k.trang("minecraft:leather_helmet", (p, man) -> {
			Tt t = trangThai(k, p, no);
			String loai = loaiTai(p);
			if (loai.isEmpty()) man.them(Khoi.dong("Chỗ bạn đứng không lạnh cũng không nắng gắt.").mau("green"));
			else man.them(Khoi.dong(anToan(loai, p, t) ? "Bạn đang chịu được, hạ quái ở đây có thể rơi vật liệu riêng." : TroLanhNong.canGi(loai)).mau(anToan(loai, p, t) ? "green" : "gold"));
			man.them(Khoi.muc("Núi Băng: mặc từ 2 món giáp da, hoặc ăn súp nấm, súp thỏ, súp củ dền (giữ ấm " + no / 1200 + " phút). Vật liệu: Băng Xanh."));
			man.them(Khoi.muc("Sa Mạc giữa trưa: đội mũ da, ăn dưa hấu, táo hay quả mọng (mát " + no / 1200 + " phút), hoặc ngâm nước. Vật liệu: Hạt Vàng."));
			man.them(Khoi.dong("Tối đa " + tran + " vật liệu mỗi giờ chơi.").mau("gray"));
		}, (p, nut) -> {});
	}

	/** Lấy trạng thái, ghi nhận món vừa ăn xong thì tính giờ no mới. */
	private static Tt trangThai(KhungCoChe k, ServerPlayer p, int no) {
		Tt t = k.nho(p, "tt", () -> new Tt(p));
		int am = daAn(p, MON_AM), mat = daAn(p, MON_MAT);
		if (am > t.am) t.denAm = Nhip2.tick() + no;
		if (mat > t.mat) t.denMat = Nhip2.tick() + no;
		t.am = am;
		t.mat = mat;
		return t;
	}

	private static int daAn(ServerPlayer p, Item[] ds) {
		int tong = 0;
		for (Item i : ds) tong += p.getStats().getValue(Stats.ITEM_USED.get(i));
		return tong;
	}

	private static String loaiTai(ServerPlayer p) {
		var w = p.level();
		return TroLanhNong.loaiKhi(Vung.cua(w, p.blockPosition()), Math.floorMod(w.getOverworldClockTime(), 24000L));
	}

	private static boolean anToan(String loai, ServerPlayer p, Tt t) {
		int manhDa = 0;
		for (EquipmentSlot o : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			var mon = p.getItemBySlot(o);
			if (mon.is(Items.LEATHER_HELMET) || mon.is(Items.LEATHER_CHESTPLATE) || mon.is(Items.LEATHER_LEGGINGS) || mon.is(Items.LEATHER_BOOTS)) manhDa++;
		}
		boolean conNo = (loai.equals("lanh") ? t.denAm : t.denMat) > Nhip2.tick();
		return TroLanhNong.duDo(loai, manhDa, p.getItemBySlot(EquipmentSlot.HEAD).is(Items.LEATHER_HELMET), conNo, p.isInWater());
	}
}

/** Phần tính thuần của lạnh nóng. */
final class TroLanhNong {
	private TroLanhNong() {}

	// ---------- Phần thuần ----------
	/** Núi Băng lạnh cả ngày; Sa Mạc chỉ gắt quanh trưa (tick 3000 tới 9000 của ngày). */
	static String loaiKhi(String vung, long gio) {
		if (vung.equals("nui_bang")) return "lanh";
		return vung.equals("sa_mac") && gio >= 3000 && gio < 9000 ? "nong" : "";
	}

	static boolean duDo(String loai, int manhDa, boolean muDa, boolean conNo, boolean trongNuoc) {
		return loai.equals("lanh") ? manhDa >= 2 || conNo : muDa || conNo || trongNuoc;
	}

	static String canGi(String loai) {
		return loai.equals("lanh") ? "Trời rét buốt: mặc từ 2 món giáp da hoặc ăn súp nấm, súp thỏ, súp củ dền, không thì sẽ chậm lại."
			: "Nắng trưa gắt: đội mũ da, ăn dưa hấu, táo, quả mọng hoặc ngâm nước, không thì đòn đánh yếu đi.";
	}
}
