package dq2coche;

import dq2nen.Bat;
import dq2nen.CoChe;
import dq2nen.GayDon;
import dq2nen.Kho2;
import dq2nen.KhungCoChe;
import dq2nen.Nhip2;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

/** Chia sẻ mục tiêu: ngồi xuống đánh một con quái để đánh dấu, cả đội thấy viền, đòn đầu của đồng đội vào nó được một nấc Thế. */
public final class CcChiaSeMucTieu implements CoChe {
	private record Dau(UUID ai, LivingEntity quai, String ten, int het, Set<UUID> daNhan) {}

	private final Map<UUID, Dau> dau = new HashMap<>();

	/** Mỗi người một nấc trên mỗi dấu; người đánh dấu chỉ được nhận khi không có đồng đội nào ở gần (đi một mình). */
	static boolean duocNac(boolean daNhan, boolean nguoiDanhDau, boolean coDongDoiGan) {
		return !daNhan && (!nguoiDanhDau || !coDongDoiGan);
	}

	/** Cộng một nấc vào số đang có, không quá day. */
	static int themMot(long daCo, int day) { return (int) Math.max(0, Math.min(day, daCo + 1)); }

	/** Nấc đang giữ dùng được: còn hạn và không phải ngay tick vừa nhận (đòn quét lan của chính cú đánh ấy không được ăn mất). */
	static boolean tieuDuoc(int nay, int het, int luc) { return nay < het && nay > luc; }

	/** Cùng đội: cả hai chưa vào đội nào của game, hoặc chung một đội. */
	private static boolean dongDoi(ServerPlayer a, ServerPlayer b) {
		return cungDoi(a.getTeam() == null ? "" : a.getTeam().getName(), b.getTeam() == null ? "" : b.getTeam().getName());
	}

	/** Theo tên đội, rỗng là chưa vào đội. Đội trang trí của danh hiệu và khung vùng (CcCanhDepGhiVaoSo) chỉ để gắn chữ cạnh tên, coi như chưa vào đội. */
	static boolean cungDoi(String a, String b) { return doiThat(a).equals(doiThat(b)); }
	private static String doiThat(String ten) { return ten.startsWith("dq2dh.") || ten.startsWith("cc195_") ? "" : ten; }

	private static boolean coDongDoi(ServerPlayer p, double tam) {
		return p.level().players().stream().anyMatch(q -> q != p && q.isAlive() && !q.isSpectator() && !q.isCreative() && !Guc.dangGuc(q) && q.distanceTo(p) <= tam && dongDoi(p, q));
	}

	@Override
	public void mo(KhungCoChe k) {
		double tam = k.so("tam", 32), he = k.so("he", 0.15);
		int lau = k.nguyen("lau", 300), moc = Math.max(1, k.nguyen("moc", 10));
		k.dongServer(dau::clear);
		k.moiNhip(200, s -> dau.values().removeIf(d -> Nhip2.tick() >= d.het()));
		k.danhTrung((p, e, nguon, st) -> {
			if (st <= 0 || nguon.getEntity() != p || Guc.dangGuc(p)) return; // đòn của thú nuôi, của người đang gục không đánh dấu, không nhận nấc
			Dau d = dau.get(e.getUUID());
			boolean con = d != null && Nhip2.tick() < d.het();
			if (p.isShiftKeyDown() && !con && GayDon.duoc(p, e) && k.hoi(p, "danh_dau", k.nguyen("hoi", 100))) {
				danhDau(k, p, e, tam, lau);
				return;
			}
			if (!con) return;
			ServerPlayer chu = p.level().getServer().getPlayerList().getPlayer(d.ai());
			if (chu == null || p != chu && !dongDoi(p, chu) || !duocNac(d.daNhan().contains(p.getUUID()), p == chu, p == chu && coDongDoi(p, tam))) return;
			d.daNhan().add(p.getUUID());
			if (e.entityTags().contains("quantri.spawner") || k.tranGio(p, "the", 1, k.nguyen("tran_gio", 40)) <= 0) return;
			var nhip = Kho2.mot("coche", "nhip_hiem");
			if (Bat.co("cc.nhip_hiem") && nhip != null) { // Nhịp hiểm đang chạy thì nấc góp vào thanh Thế của nó
				int day = Json2.nguyen(nhip.getAsJsonObject("so"), "day", 4), the = themMot(HoSo.docSo(p, "cc.nhip_hiem.the"), day);
				HoSo.ghiSo(p, "cc.nhip_hiem.the", the);
				k.nhanh(p, "Theo dấu " + d.ten() + ": Thế " + the + "/" + day + ".", ChatFormatting.AQUA);
			} else {
				int[] the = k.nho(p, "the", () -> new int[2]);
				the[0] = Nhip2.tick() + k.nguyen("giu", 200);
				the[1] = Nhip2.tick();
				k.nhanh(p, "Theo dấu " + d.ten() + ": đòn kế tiếp trong " + k.nguyen("giu", 200) / 20 + " giây mạnh thêm " + Math.round(he * 100) + "%.", ChatFormatting.AQUA);
			}
			p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.7F, 1.4F);
			if (p == chu) return;
			long giup = HoSo.congSo(chu, k.khoa("giup"), 1);
			if (giup % moc == 0 && k.tranGio(chu, "qua", 1, k.nguyen("tran_gio_qua", 2)) > 0) k.qua(chu, "nl:tro_canh", k.nguyen("qua", 2));
		});
		k.lopDon(d -> {
			// đòn của thú nuôi, gai phản và cú đánh vào vật nuôi, dân làng không tiêu nấc
			if (!d.nguoiDanh() || d.tuChieu() || d.nguon().getEntity() != d.nguoi() || d.nguon().is(DamageTypes.THORNS) || !GayDon.duoc(d.nguoi(), d.doi())) return 1;
			int[] the = k.nho(d.nguoi(), "the", () -> new int[2]);
			if (!tieuDuoc(Nhip2.tick(), the[0], the[1])) return 1;
			the[0] = 0;
			d.nguoi().level().playSound(null, d.nguoi().blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1F, 0.8F);
			return 1 + he;
		});
		k.trang("minecraft:spyglass", (p, man) -> {
			man.them(Khoi.dong("Ngồi xuống rồi đánh trúng một con quái để đánh dấu: nó hiện viền " + lau / 20 + " giây. Đòn đầu của đồng đội vào nó được một nấc Thế. Đi một mình thì đòn kế tiếp của bạn được nấc đó."));
			var cua = dau.values().stream().filter(d -> d.ai().equals(p.getUUID()) && Nhip2.tick() < d.het()).findFirst();
			man.them(Khoi.dong(cua.map(d -> "Đang đánh dấu " + d.ten() + ", còn " + (d.het() - Nhip2.tick()) / 20 + " giây.").orElse("Bạn chưa đánh dấu con nào.")).mau("gold"));
			long giup = HoSo.docSo(p, k.khoa("giup"));
			man.them(Khoi.thanh("Đồng đội đã đánh theo dấu của bạn " + giup + " lần, còn " + (moc - giup % moc) + " lần tới phần quà Tro Canh", (double) (giup % moc) / moc).mau("green"));
		}, (p, nut) -> {});
	}

	private void danhDau(KhungCoChe k, ServerPlayer p, LivingEntity e, double tam, int lau) {
		String ten = e.getName().getString();
		for (Dau d : dau.values()) if (d.ai().equals(p.getUUID())) d.quai().removeEffect(MobEffects.GLOWING); // viền cũ tắt theo dấu cũ
		dau.values().removeIf(d -> d.ai().equals(p.getUUID()));
		dau.put(e.getUUID(), new Dau(p.getUUID(), e, ten, Nhip2.tick() + lau, new HashSet<>()));
		e.addEffect(new MobEffectInstance(MobEffects.GLOWING, lau, 0, false, false));
		p.level().playSound(null, e.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8F, 1.6F);
		k.nhanh(p, "Đã đánh dấu " + ten + (coDongDoi(p, tam) ? "." : ": đánh trúng nó thêm lần nữa để lấy một nấc Thế."), ChatFormatting.GOLD);
		for (ServerPlayer q : p.level().players())
			if (q != p && q.distanceTo(p) <= tam && dongDoi(p, q)) k.nhanh(q, p.getScoreboardName() + " đánh dấu " + ten + ": đòn đầu của bạn được một nấc Thế.", ChatFormatting.GOLD);
	}
}
