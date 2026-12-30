package dq2coche;

import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Khoi2;
import dq2nen.LopDon;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;

/** Thưởng theo vai đóng góp: trong trận boss đếm sát thương, đỡ đòn, chữa và cứu, khống chế; phần nào bạn gánh nhiều nhất thì tính theo phần ấy. */
public final class CcThuongTheoVaiDongGop implements CoChe {
	private static final String[] MUC = {"Sát thương", "Đỡ đòn", "Chữa và cứu", "Khống chế"};
	private static final class Phien {
		final Mob m;
		int luc;
		UUID cuoi;
		final Map<UUID, double[]> diem = new HashMap<>(), truoc = new HashMap<>();
		final Set<Holder<MobEffect>> dangBi = new HashSet<>();
		Phien(Mob m) { this.m = m; }
	}

	private final Map<UUID, Phien> phien = new HashMap<>();

	@Override
	public void mo(KhungCoChe k) {
		int coBan = k.nguyen("co_ban", 4), them = k.nguyen("them", 8), tran = k.nguyen("tran_tro", 40);
		double san = k.so("san", 0.1);
		k.dongServer(phien::clear);
		k.ra(p -> phien.values().forEach(t -> {
			t.diem.remove(p.getUUID());
			t.truoc.remove(p.getUUID());
		}));
		LopDon.nghe((d, st) -> { // số sát thương thật, gồm cả chiêu; không được ném lỗi ra ngoài đòn đánh
			try {
				Phien t = k.bat() ? theo(d.doi()) : null;
				if (t == null) return;
				UUID u = t.cuoi = d.nguoi().getUUID();
				cong(t, u, 0, Math.min(st, d.doi().getHealth()));
				// boss rũ hiệu ứng mỗi nửa giây: đợi một tick để hiệu ứng của chính đòn này bám vào rồi ghi công ngay
				k.sau(1, () -> khongChe(t, u));
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] dem dong gop loi", e);
			}
		});
		k.biDanh((p, e, s, st) -> {
			Phien t = theo(e);
			if (t != null) cong(t, p.getUUID(), 1, Math.max(st, Nhip2.truocGiap(p))); // sức đòn đã đứng ra chịu, không phải máu mất: giáp dày không được thiệt phần
		});
		k.moiNhip(20, s -> {
			phien.values().removeIf(t -> t.m.isRemoved() || Nhip2.tick() - t.luc > 1200);
			for (Phien t : phien.values()) moiGiay(t, CcCapBossCongSinh.quanh(t.m, 16));
		});
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> {
			Phien t = phien.values().stream().filter(x -> !x.m.isAlive() && CcCapBossCongSinh.maBoss(x.m.entityTags()).equals(ma)).findFirst().orElse(null);
			if (t == null) return;
			phien.remove(t.m.getUUID());
			double[] tong = new double[MUC.length];
			t.diem.values().forEach(d -> Arrays.setAll(tong, i -> tong[i] + d[i]));
			t.diem.forEach((u, d) -> {
				ServerPlayer p = s.getPlayerList().getPlayer(u);
				int so = thuong(d, tong, san, coBan, them), nhat = noiNhat(d, tong);
				if (p == null || so == 0) return;
				HoSo.congSo(p, k.khoa("nhat." + nhat), 1);
				StringBuilder chu = new StringBuilder("Trận vừa rồi, phần của bạn:");
				for (int i = 0; i < MUC.length; i++) chu.append(' ').append(MUC[i]).append(' ').append(Math.round(100 * phan(d, tong, i))).append(" %.");
				k.quen(p, "cuoi");
				k.nho(p, "cuoi", chu::toString);
				int duoc = k.tranGio(p, "tro", so, tran);
				if (duoc > 0) k.qua(p, "nl:tro_canh", duoc);
				k.nhanh(p, "Trận này bạn nổi bật nhất ở phần " + MUC[nhat].toLowerCase(Locale.ROOT) + ".", ChatFormatting.AQUA);
			});
		});
		k.trang("minecraft:shield", (p, man) -> {
			man.them(Khoi.dong("Đỡ khiên, chịu đòn, ném thuốc chữa, cứu bạn gục, làm boss chậm hay yếu đều được tính như sát thương."))
				.them(Khoi.dong(k.nho(p, "cuoi", () -> "Chưa hạ boss nào từ lúc bạn vào.")));
			for (int i = 0; i < MUC.length; i++) man.them(Khoi.muc(MUC[i] + ": dẫn đầu " + HoSo.docSo(p, k.khoa("nhat." + i)) + " trận").mau("gold"));
		}, (p, nut) -> {});
	}

	/** Mỗi giây: khiên đỡ, máu được chữa (người chữa là ai vừa ném thuốc hoặc giữ vai Tế Tự ở gần), người gục được kéo dậy, hiệu ứng mới trên boss. */
	private void moiGiay(Phien t, List<ServerPlayer> ds) {
		Map<ServerPlayer, double[]> nay = new HashMap<>();
		for (ServerPlayer p : ds) nay.put(p, new double[] {p.getHealth(), p.getStats().getValue(Stats.CUSTOM.get(Stats.DAMAGE_BLOCKED_BY_SHIELD)) / 10.0,
			p.getStats().getValue(Stats.ITEM_USED.get(Items.SPLASH_POTION)) + p.getStats().getValue(Stats.ITEM_USED.get(Items.LINGERING_POTION)), Guc.dangGuc(p) ? 1 : 0, 0});
		nay.forEach((p, moi) -> moi[4] = t.truoc.containsKey(p.getUUID()) && moi[2] > t.truoc.get(p.getUUID())[2] ? 1 : 0); // vừa ném thuốc
		nay.forEach((p, moi) -> {
			double[] cu = t.truoc.get(p.getUUID());
			if (cu == null) return;
			cong(t, p.getUUID(), 1, moi[1] - cu[1]);
			boolean day = cu[3] == 1 && moi[3] == 0;
			if (!day && moi[0] - cu[0] < 3) return; // hồi máu tự nhiên mỗi giây không tới mức này
			ds.stream().filter(q -> q != p && !Guc.dangGuc(q) && q.distanceToSqr(p) <= (day ? 16 : 64)
				&& (day || nay.get(q)[4] == 1 || t.truoc.containsKey(q.getUUID()) && t.truoc.get(q.getUUID())[4] == 1 || Noi.vai.vai(q).equals("te_tu")))
				.findFirst().ifPresent(q -> cong(t, q.getUUID(), 2, day ? 20 : moi[0] - cu[0]));
		});
		t.truoc.clear(); // ai rời vòng thì lần sau đo lại từ đầu
		nay.forEach((p, moi) -> t.truoc.put(p.getUUID(), moi));
		// hiệu ứng không đi kèm đòn đánh: ai vừa ném thuốc thì của người ấy, không thì của người đánh cuối
		khongChe(t, nay.entrySet().stream().filter(x -> x.getValue()[4] == 1).map(x -> x.getKey().getUUID()).findFirst().orElse(t.cuoi));
	}

	private static void khongChe(Phien t, UUID u) {
		int moi = moiBi(t.dangBi, List.of(MobEffects.SLOWNESS, MobEffects.WEAKNESS, MobEffects.GLOWING), t.m::hasEffect);
		if (u != null) cong(t, u, 3, moi);
	}

	/** Số hiệu ứng vừa bám vào so với lần soát trước; cái đã tắt thì quên để lần sau tính lại. */
	static <T> int moiBi(Set<T> dangBi, List<? extends T> xet, Predicate<T> co) {
		int moi = 0;
		for (T h : xet) {
			if (!co.test(h)) dangBi.remove(h);
			else if (dangBi.add(h)) moi++;
		}
		return moi;
	}

	private Phien theo(LivingEntity e) {
		if (!(e instanceof Mob m) || CcCapBossCongSinh.maBoss(m.entityTags()).isEmpty()) return null;
		Phien t = phien.computeIfAbsent(m.getUUID(), u -> new Phien(m));
		t.luc = Nhip2.tick();
		return t;
	}

	private static void cong(Phien t, UUID u, int muc, double so) {
		if (so > 0) t.diem.computeIfAbsent(u, x -> new double[MUC.length])[muc] += so;
	}

	static double phan(double[] toi, double[] tong, int i) {
		return tong[i] > 0 ? toi[i] / tong[i] : 0;
	}

	static int noiNhat(double[] toi, double[] tong) {
		int nhat = 0;
		for (int i = 1; i < toi.length; i++) if (phan(toi, tong, i) > phan(toi, tong, nhat)) nhat = i;
		return nhat;
	}

	/** Phần lớn nhất trong các mục quyết định thưởng; không mục nào đạt sàn thì không có gì. */
	static int thuong(double[] toi, double[] tong, double san, int coBan, int them) {
		double phan = phan(toi, tong, noiNhat(toi, tong));
		return phan < san ? 0 : coBan + (int) Math.round(them * phan);
	}
}
