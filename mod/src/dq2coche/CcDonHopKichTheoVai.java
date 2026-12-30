package dq2coche;

import dq2nen.*;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Đòn hợp kích theo vai: hai vai khác nhau cùng ra chiêu lên một con trong hai giây thì nổ hiệu ứng theo cặp lối đánh. Đi một mình thì đánh đủ nhịp vào một con. */
public final class CcDonHopKichTheoVai implements CoChe {
	private static final String[] VIEC = {"con quái yếu đi, hai người chịu đòn nhẹ hơn", "thêm một đòn nặng và đẩy lùi", "hai người được máu tạm",
		"một đòn rất nặng vào đúng con ấy", "nổ lan sang quái đứng quanh", "cả bầy quanh đó bị trói chân và lộ hình"};
	private final Map<UUID, DauChieu> dau = new HashMap<>();
	private boolean dangNo;

	@Override public void mo(KhungCoChe k) {
		k.lopDon(d -> {
			if (d.nguoiDanh() && !dangNo && GayDon.duoc(d.nguoi(), d.doi())) ghiChieu(k, d.nguoi(), d.doi(), d.tuChieu());
			return 1;
		});
		k.moiNhip(200, s -> dau.values().removeIf(x -> Nhip2.tick() - x.cuoi() > 200));
		k.ra(p -> dau.values().removeIf(x -> x.ai().equals(p.getUUID())));
		k.dongServer(dau::clear);
		k.trang("minecraft:end_crystal", (p, man) -> {
			man.them(Khoi.dong("Hai người thuộc hai vai khác nhau cùng ra chiêu trúng một con trong hai giây thì nổ hợp kích; chiêu chỉ hỗ trợ không tính. Đi một mình: đánh trúng cùng một con bốn nhịp, đòn thường hay chiêu đều được, các nhịp cách nhau từ một tới mười giây."));
			man.them(Khoi.dong("Lối thủ: Hiệp Sĩ, Thiết Vệ, Trọng Trận. Lối công: Cuồng Chiến, Ảnh Sát, Tiễn Thủ, Thương Kỵ. Lối phép: các vai còn lại.").mau("gray"));
			long co = HoSo.docSo(p, k.khoa("co"));
			for (int i = 0; i < LuatHopKich.CAP.length; i++) man.them(Khoi.muc(LuatHopKich.TEN[i] + " (" + LuatHopKich.CAP[i] + "): " + VIEC[i] + ((co & 1L << i) != 0 ? ", đã từng nổ" : ", chưa nổ lần nào")));
		}, (p, nut) -> {});
	}

	private void ghiChieu(KhungCoChe k, ServerPlayer p, LivingEntity e, boolean chieu) {
		String vai = Noi.vai.vai(p).isEmpty() ? Mon2.vai(p.getMainHandItem()) : Noi.vai.vai(p);
		if (LuatHopKich.nhom(vai) < 0) return;
		int nay = Nhip2.tick();
		DauChieu cu = dau.get(e.getUUID());
		int cua = k.nguyen("cua", 40), cap = !chieu || cu == null || !LuatHopKich.giu(cu, p.getUUID(), nay, cua) ? -1 : LuatHopKich.capCua(cu.vai(), vai);
		if (cap >= 0 && k.conHoi(p, "no") == 0) {
			dau.remove(e.getUUID());
			ServerPlayer ban = p.level().getServer().getPlayerList().getPlayer(cu.ai());
			k.hoi(p, "no", k.nguyen("hoi", 200));
			k.sau(1, () -> no(k, p, ban, e, cap));
			return;
		}
		if (!chieu && LuatHopKich.giu(cu, p.getUUID(), nay, cua)) return; // đòn thường của người khác không xoá chiêu đang chờ bạn đánh
		DauChieu moi = LuatHopKich.don(cu, p.getUUID(), vai, nay, chieu);
		dau.put(e.getUUID(), moi);
		// hồi một mình tính riêng, để một đợt đi lẻ không chặn đòn đánh cặp ngay sau đó
		if (moi.lan() >= k.nguyen("lan_mot_minh", 4) && k.conHoi(p, "rieng") == 0 && k.conHoi(p, "no") == 0) {
			dau.remove(e.getUUID());
			k.hoi(p, "rieng", k.nguyen("hoi_mot_minh", 600));
			int[] xoay = k.nho(p, "xoay", () -> new int[1]);
			int minh = LuatHopKich.capMotMinh(LuatHopKich.nhom(vai), xoay[0]++);
			k.sau(1, () -> no(k, p, null, e, minh));
		}
	}

	private void no(KhungCoChe k, ServerPlayer p, ServerPlayer ban, LivingEntity e, int cap) {
		if (p.isRemoved() || !p.isAlive() || Guc.dangGuc(p) || e.level() != p.level() || k.tranGio(p, "no", 1, k.nguyen("tran_gio", 60)) == 0) return;
		List<ServerPlayer> doi = ban == null || ban.isRemoved() || ban.level() != p.level() ? List.of(p) : List.of(p, ban);
		double goc = GayDon.goc(p);
		p.level().sendParticles(ParticleTypes.ENCHANTED_HIT, e.getX(), e.getY(0.6), e.getZ(), 30, 0.6, 0.6, 0.6, 0.3);
		p.level().playSound(null, e.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.6f, 1.6f);
		dangNo = true;
		try {
			switch (cap) {
				case 0 -> {
					e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1), p);
					doi.forEach(q -> q.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 0)));
				}
				case 1 -> {
					if (GayDon.don(p, e, goc * k.so("pha_the", 0.8)) && e.entityTags().stream().noneMatch(t -> t.startsWith("dqboss"))) day(e, p.position(), k.so("day", 1.1));
				}
				case 2 -> doi.forEach(q -> q.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1)));
				case 3 -> GayDon.don(p, e, goc * k.so("kep_gong", 1.6));
				default -> {
					for (LivingEntity x : p.level().getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(4), x -> GayDon.duoc(p, x))) {
						if (cap == 4) GayDon.don(p, x, goc * k.so("no_chu", 0.7));
						else {
							x.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2), p);
							x.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0), p);
						}
					}
				}
			}
		} finally { dangNo = false; }
		for (ServerPlayer q : doi) {
			k.nhanh(q, "Hợp kích " + LuatHopKich.TEN[cap] + "!", ChatFormatting.GOLD);
			long co = HoSo.docSo(q, k.khoa("co"));
			if ((co & 1L << cap) != 0) continue;
			HoSo.ghiSo(q, k.khoa("co"), co | 1L << cap);
			k.qua(q, "nl:trang_su", k.nguyen("thuong_lan_dau", 1));
		}
	}

	private static void day(LivingEntity e, Vec3 tu, double luc) {
		Vec3 h = e.position().subtract(tu).horizontal().normalize().scale(luc);
		e.push(h.x, 0.3, h.z);
	}
}

/** Dấu trên một con quái: ai đánh, vai gì, lúc trúng cuối, lúc tính nhịp cuối, số nhịp (cho người đi một mình) và lúc chiêu trúng cuối. */
record DauChieu(UUID ai, String vai, int cuoi, int nhip, int lan, int chieu) {}

/** Phần tính của hợp kích. */
final class LuatHopKich {
	static final String[] CAP = {"thủ + thủ", "thủ + công", "thủ + phép", "công + công", "công + phép", "phép + phép"};
	static final String[] TEN = {"Thành Đồng", "Phá Thế", "Khiên Chú", "Kẹp Gọng", "Nổ Chú", "Phong Toả"};
	private static final int[][] BANG = {{0, 1, 2}, {1, 3, 4}, {2, 4, 5}};

	/** 0 thủ, 1 công, 2 phép; -1 khi không phải mã vai. */
	static int nhom(String vai) {
		return switch (vai) {
			case "hiep_si", "thiet_ve", "trong_tran" -> 0;
			case "cuong_chien", "anh_sat", "tien_thu", "thuong_ky" -> 1;
			case "chu_su", "te_tu", "hoa_khi_su", "ngu_linh_su", "phong_an_su" -> 2;
			default -> -1;
		};
	}

	static int capCua(String a, String b) { return a.equals(b) || nhom(a) < 0 || nhom(b) < 0 ? -1 : BANG[nhom(a)][nhom(b)]; }
	static int capMotMinh(int nhom, int lan) { return BANG[nhom][Math.floorMod(lan, 3)]; }
	static final int CHUA_CHIEU = -1_000_000;

	/** Dấu đang giữ chiêu còn mới của người khác. */
	static boolean giu(DauChieu cu, UUID ai, int nay, int cua) { return cu != null && !cu.ai().equals(ai) && nay - cu.chieu() <= cua; }

	/** Một lần trúng nữa: cùng người trong mười giây thì đếm thêm nhịp nếu cách nhịp trước ít nhất một giây, không thì đếm lại. */
	static DauChieu don(DauChieu cu, UUID ai, String vai, int nay, boolean chieu) {
		if (cu == null || !cu.ai().equals(ai) || nay - cu.cuoi() > 200) return new DauChieu(ai, vai, nay, nay, 1, chieu ? nay : CHUA_CHIEU);
		boolean them = nay - cu.nhip() >= 20;
		return new DauChieu(ai, vai, nay, them ? nay : cu.nhip(), them ? cu.lan() + 1 : cu.lan(), chieu ? nay : cu.chieu());
	}
}
