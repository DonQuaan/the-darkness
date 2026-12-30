package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Vung;
import dqchung.Guc;
import dqchung.Khoi;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;

/** Thời tiết có luật (CC-098): bão sét, sương độc, tuyết dày đổi cách đánh; báo trước rồi mới có hiệu lực. */
public final class CcThoiTietCoLuat implements CoChe {
	/** Trạng thái tạm của một người: loại thời tiết quanh họ, lúc bắt đầu, đã có hiệu lực chưa. */
	private static final class Tt { String loai = ""; int tu; boolean hieuLuc; }
	@Override
	public void mo(KhungCoChe k) {
		int bao = k.nguyen("bao_truoc_tick", 600), tran = k.nguyen("tran_gio", 12);
		double set = k.so("he_bao_set", 1.15), suong = k.so("he_suong", 0.7), tam = k.so("tam_nhin", 8);
		k.moiNguoi(20, p -> {
			Tt t = k.nho(p, "tt", Tt::new);
			String loai = loaiTai(p);
			if (!loai.equals(t.loai)) {
				t.loai = loai;
				t.tu = Nhip2.tick();
				t.hieuLuc = false;
				if (!loai.isEmpty() && k.hoi(p, "bao_" + loai, 1200)) bao(p, loai, bao / 20);
			}
			if (loai.isEmpty() || !daHieuLuc(Nhip2.tick(), t.tu, bao)) return;
			if (!t.hieuLuc) Chu.nhanh(p, ten(loai) + " đã tới, luật mới bắt đầu.", ChatFormatting.RED);
			t.hieuLuc = true;
			if (!ngoaiTroi(p) || Guc.dangGuc(p)) return;
			if (loai.equals("tuyet_day") && !p.getItemBySlot(EquipmentSlot.FEET).is(Items.LEATHER_BOOTS)) p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0));
			if (loai.equals("suong_doc") && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 60, 0));
		});
		Nhip2.moiNguoi(200, p -> { if (!k.bat()) k.quen(p, "tt"); }); // tắt giữa chừng thì quên, bật lại phải báo trước từ đầu
		k.lopDon(d -> {
			Tt t = k.nho(d.nguoi(), "tt", Tt::new);
			if (!t.hieuLuc || !ngoaiTroi(d.nguoi())) return 1;
			return he(t.loai, d.nguoiDanh(), d.nguoi().distanceTo(d.doi()), d.nguoi().getItemBySlot(EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE), set, suong, tam);
		});
		k.haQuai((p, e, nguon) -> {
			Tt t = k.nho(p, "tt", Tt::new);
			if (!t.hieuLuc || !CcXuongGiaCongTheoGio.laDich(e) || !ngoaiTroi(p) || Guc.dangGuc(p) || k.tranGio(p, "tro", 1, tran) == 0) return;
			NguyenLieu.roi(p, "tro_canh", 1);
			k.nhanh(p, "Hạ quái giữa " + ten(t.loai).toLowerCase() + ": thêm Tro Canh.", ChatFormatting.AQUA);
		});
		k.trang("minecraft:lightning_rod", (p, man) -> {
			Tt t = k.nho(p, "tt", Tt::new);
			if (t.loai.isEmpty()) man.them(Khoi.dong("Trời quanh bạn đang yên.").mau("green"));
			else man.them(Khoi.dong(ten(t.loai) + (t.hieuLuc ? " đang có hiệu lực." : " sắp có hiệu lực, hãy chuẩn bị.")).mau("gold"));
			for (String x : new String[] {"bao_set", "suong_doc", "tuyet_day"}) man.them(Khoi.muc(ten(x) + ": " + luat(x)));
			man.them(Khoi.dong("Hạ quái ngoài trời giữa thời tiết xấu được thêm Tro Canh, tối đa " + tran + " lần mỗi giờ chơi.").mau("gray"));
		}, (p, nut) -> {});
	}

	private static void bao(ServerPlayer p, String loai, int giay) {
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BELL_BLOCK, SoundSource.AMBIENT, 1f, 0.7f);
		Chu.chat(p, ten(loai) + " sắp ập tới, " + giay + " giây nữa. " + luat(loai), ChatFormatting.YELLOW);
	}

	private static boolean ngoaiTroi(ServerPlayer p) { return p.level().canSeeSky(p.blockPosition()); }

	private static String loaiTai(ServerPlayer p) {
		var w = p.level();
		var o = p.blockPosition();
		var b = w.getBiome(o).value();
		return loai(w.isRaining(), w.isThundering(), b.hasPrecipitation(), b.coldEnoughToSnow(o, w.getSeaLevel()), Vung.cua(w, o));
	}

	// ---------- Phần thuần ----------
	static String loai(boolean mua, boolean sam, boolean coGiot, boolean tuyet, String vung) {
		if (!mua || !coGiot) return "";
		if (tuyet) return "tuyet_day";
		if (sam) return "bao_set";
		return vung.equals("rung_dam") || vung.equals("nghia_dia") ? "suong_doc" : "";
	}

	static boolean daHieuLuc(int nay, int tu, int bao) { return nay - tu >= bao; }

	/** Bão sét: đòn của bạn mạnh hơn, đòn trúng bạn cũng mạnh hơn trừ khi mặc áo da. Sương độc: cách xa quá tầm nhìn thì yếu đi. */
	static double he(String loai, boolean nguoiDanh, double xa, boolean aoDa, double heSet, double heSuong, double tam) {
		if (loai.equals("bao_set")) return nguoiDanh || !aoDa ? heSet : 1;
		return loai.equals("suong_doc") && xa > tam ? heSuong : 1;
	}

	static String ten(String loai) {
		return switch (loai) {
			case "bao_set" -> "Bão sét";
			case "suong_doc" -> "Sương độc";
			default -> "Tuyết dày";
		};
	}

	static String luat(String loai) {
		return switch (loai) {
			case "bao_set" -> "Ngoài trời ai cũng ướt nên đòn hai bên đều mạnh hơn; mặc áo da hoặc đứng dưới mái để đỡ điện.";
			case "suong_doc" -> "Đánh từ xa yếu đi, kể cả quái bắn bạn; đội mũ kẻo mau đói, và áp sát mà đánh.";
			default -> "Đi ngoài trời bị chậm; mang giày da hoặc ở chỗ có mái che.";
		};
	}
}
