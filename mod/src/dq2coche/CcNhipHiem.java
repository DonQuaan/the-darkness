package dq2coche;

import dq2nen.*;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Nhịp hiểm: đỡ chuẩn hay né kịp thì được nấc Thế hiểm, máu dưới một phần tư thì gấp đôi. Thế đầy làm đòn kế tiếp nặng hơn. */
public final class CcNhipHiem implements CoChe {
	/** Số nấc Thế cho một lần đỡ hay né. */
	static int nac(double mau, double mauToiDa, double nguong) {
		return mauToiDa > 0 && mau < nguong * mauToiDa ? 2 : 1;
	}

	/** Cộng nấc, không quá day. */
	static int cong(int daCo, int them, int day) {
		return Math.max(0, Math.min(day, daCo + them));
	}

	/** Đỡ chuẩn: khiên chắn trọn đòn và mới giơ không quá cua tick. */
	static boolean doChuan(boolean dangDo, int tickGio, double mauMat, int cua) {
		return dangDo && tickGio <= cua && mauMat <= 0.01;
	}

	/** Né: lượt trước ở trong tầm, giờ con quái đã cách xa hơn tam một khối, chính người chơi đã rời đi và không bị chạm. */
	static boolean neKip(double cach, double tam, double daDi, boolean biCham, boolean quaiBiDay) {
		return cach >= tam + 1 && daDi >= 1.5 && !biCham && !quaiBiDay;
	}

	/** Chỗ người chơi đứng lúc con quái còn trong tầm; luc: tick ghi. */
	record Gan(Vec3 cho, int luc) {}

	/** Quá một giây rưỡi thì không còn là vừa né: quái đi xa rồi quay lại không được tính. */
	static boolean conMoi(int luc, int nay) { return nay - luc <= 30; }

	@Override
	public void mo(KhungCoChe k) {
		double nguong = k.so("nguong", 0.25), thuong = k.so("thuong", 0.3), tam = k.so("tam_ne", 1.5);
		int day = k.nguyen("day", 4), cua = k.nguyen("cua_do", 12), hoiNe = k.nguyen("hoi_ne", 60), tran = k.nguyen("tran_gio", 120);
		String the = k.khoa("the"), doKhac = "cc.do_chuan.lan"; // sổ đếm của cơ chế Đỡ chuẩn, bật thì lần đỡ của nó cũng tính
		k.biDanh((p, doi, s, st) -> {
			k.<int[]>nho(p, "cham", () -> new int[] {-100})[0] = Nhip2.tick();
			long[] lan = k.nho(p, "lan", () -> new long[] {HoSo.docSo(p, doKhac)});
			boolean quaSo = HoSo.docSo(p, doKhac) > lan[0];
			lan[0] = HoSo.docSo(p, doKhac);
			if (!Guc.dangGuc(p) && (quaSo || doChuan(p.isBlocking(), p.getTicksUsingItem(), st, cua)) && k.hoi(p, "do", 10))
				thuongThe(k, p, "Đỡ chuẩn", the, nac(p.getHealth(), p.getMaxHealth(), nguong), day, tran);
		});
		k.moiNguoi(10, p -> {
			k.nho(p, "lan", () -> new long[] {HoSo.docSo(p, doKhac)}); // chốt số cũ trước khi bị đánh
			if (Nhip2.tuGiaoChien(p) > 200 || Guc.dangGuc(p)) { k.quen(p, "gan"); return; } // hết giao chiến thì quên
			Map<UUID, Gan> gan = k.nho(p, "gan", HashMap::new);
			int nay = Nhip2.tick();
			gan.values().removeIf(g -> !conMoi(g.luc(), nay));
			boolean cham = nay - k.<int[]>nho(p, "cham", () -> new int[] {-100})[0] <= 20;
			for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(6), x -> x.isAlive() && x.getTarget() == p)) {
				double cach = m.distanceTo(p) - (m.getBbWidth() + p.getBbWidth()) / 2;
				if (cach <= tam) gan.put(m.getUUID(), new Gan(p.position(), nay));
				if (cach < tam + 1) continue;
				Gan cu = gan.remove(m.getUUID());
				if (cu != null && neKip(cach, tam, cu.cho().distanceTo(p.position()), cham, m.hurtTime > 0) && k.hoi(p, "ne", hoiNe))
					thuongThe(k, p, "Né kịp", the, nac(p.getHealth(), p.getMaxHealth(), nguong), day, tran);
			}
		});
		k.lopDon(d -> {
			// đòn của thú nuôi, gai phản và cú đánh vào vật nuôi, dân làng không tiêu Thế
			if (!d.nguoiDanh() || d.tuChieu() || d.nguon().getEntity() != d.nguoi() || d.nguon().is(DamageTypes.THORNS) || !GayDon.duoc(d.nguoi(), d.doi()) || HoSo.docSo(d.nguoi(), the) < day) return 1;
			HoSo.ghiSo(d.nguoi(), the, 0);
			k.nhanh(d.nguoi(), "Thế hiểm bung ra, đòn này nặng hơn.", ChatFormatting.GOLD);
			d.nguoi().level().playSound(null, d.nguoi().blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 0.7f);
			return 1 + thuong;
		});
		k.trang("minecraft:shield", (p, man) -> {
			long co = HoSo.docSo(p, the);
			man.them(Khoi.thanh("Thế hiểm " + co + "/" + day, (double) co / day)).them(Khoi.dong("Đỡ chuẩn: giơ khiên ngay trước khi đòn tới. Né: đang sát con quái thì lùi nhanh khỏi tầm nó mà không bị chạm."));
			man.them(Khoi.dong("Mỗi lần được một nấc, máu dưới một phần tư thì được hai nấc. Đầy thanh: đòn kế tiếp mạnh thêm " + Math.round(thuong * 100) + "%."));
		}, (p, nut) -> {});
	}

	private static void thuongThe(KhungCoChe k, ServerPlayer p, String vi, String the, int xin, int day, int tran) {
		int co = (int) HoSo.docSo(p, the);
		if (co >= day) return;
		int duoc = k.tranGio(p, "the", xin, tran);
		if (duoc <= 0) return;
		int moi = cong(co, duoc, day);
		HoSo.ghiSo(p, the, moi);
		k.nhanh(p, vi + ": Thế hiểm " + moi + "/" + day + (xin > 1 ? ", nhịp hiểm được gấp đôi." : "."), ChatFormatting.AQUA);
		p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.7f, moi >= day ? 2f : 1.3f);
	}
}
