package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dqchung.Guc;
import dqchung.HoSo;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Tấu nhạc: gần nhà, bấm đủ nốt trên khối nốt nhạc hay chuông thì người đang nghỉ quanh đó có sĩ khí, trận kế không bị tối mắt, mù hay chóng mặt. */
public final class CcTauNhacHoiSiKhi implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		String khi = Mon2.khoa(k.khoa("khi"));
		long day = k.nguyen("giay", 120) * 20L;
		k.dungKhoi((p, tay, o) -> {
			BlockState t = p.level().getBlockState(o.getBlockPos());
			if (tay == InteractionHand.MAIN_HAND && (t.is(Blocks.NOTE_BLOCK) || t.is(Blocks.BELL)) && !(p.isShiftKeyDown() && !(p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty()))) not(k, p, khi, day);
			return InteractionResult.PASS; // để khối vẫn kêu như thường
		});
		// trận đấu: bị quái đánh, hoặc đánh quái dữ; chém con vật thường thì không tính
		k.biDanh((p, e, s, st) -> k.nho(p, "tran", () -> new int[] {Integer.MIN_VALUE / 2})[0] = Nhip2.tick());
		k.danhTrung((p, e, s, st) -> {
			if (e instanceof Enemy) k.nho(p, "tran", () -> new int[1])[0] = Nhip2.tick();
		});
		k.moiNguoi(10, p -> {
			long con = HoSo.docSo(p, khi);
			if (con <= 0) return;
			int tu = Nhip2.tick() - k.nho(p, "tran", () -> new int[] {Integer.MIN_VALUE / 2})[0];
			long moi = conLai(con, day, tu, 10);
			if (moi != con) HoSo.ghiSo(p, khi, moi);
			if (tu >= 600) return;
			boolean so = false;
			for (var h : List.of(MobEffects.DARKNESS, MobEffects.BLINDNESS, MobEffects.NAUSEA)) so |= p.removeEffect(h);
			if (so) k.nhanh(p, "Khúc nhạc ở nhà còn vang, nỗi sợ không bám được bạn.", ChatFormatting.GOLD);
		});
	}

	private void not(KhungCoChe k, ServerPlayer p, String khi, long day) {
		var cauHinh = p.getRespawnConfig();
		var nha = cauHinh != null ? cauHinh.respawnData() : p.level().getServer().overworld().getRespawnData();
		double gan = k.so("gan", 32);
		if (Guc.dangGuc(p) || nha.dimension() != p.level().dimension() || nha.pos().distSqr(p.blockPosition()) > gan * gan) return;
		Deque<Integer> ds = k.nho(p, "not", ArrayDeque::new);
		int can = k.nguyen("not", 6);
		if (!them(ds, Nhip2.tick(), k.nguyen("cua_so", 600), k.nguyen("cach", 4), can)) {
			if (ds.size() == 1) k.nhanh(p, "Đang tấu: bấm đủ " + can + " nốt để người đang nghỉ quanh đây lên sĩ khí.", ChatFormatting.AQUA);
			return;
		}
		double nghe = k.so("nghe", 12);
		List<ServerPlayer> khan = p.level().players().stream().filter(q -> q.isAlive() && !q.isSpectator() && !Guc.dangGuc(q) && q.distanceTo(p) <= nghe && Nhip2.tuGiaoChien(q) >= 600 && HoSo.docSo(q, khi) < day).toList();
		if (khan.isEmpty()) k.nhanh(p, "Quanh đây ai đang nghỉ cũng đã đầy sĩ khí.", ChatFormatting.GRAY);
		else if (k.tranGio(p, "bai", 1, k.nguyen("bai_gio", 4)) == 0) k.nhanh(p, "Tay đã mỏi, để giờ chơi sau hãy tấu tiếp.", ChatFormatting.GRAY);
		else for (ServerPlayer q : khan) {
			HoSo.ghiSo(q, khi, day);
			Chu.chat(q, "Nghe khúc nhạc của " + p.getScoreboardName() + ", bạn lên sĩ khí: trận sau không bị tối mắt, mù hay chóng mặt trong " + day / 20 + " giây.", ChatFormatting.GOLD);
		}
	}

	// ---------- Phần tính ----------
	/** Ghi một nốt gõ lúc nay; nốt dồn sát hơn cach tick thì bỏ. true khi vừa đủ can nốt trong cua_so tick, và bắt đầu lại bản mới. */
	static boolean them(Deque<Integer> ds, int nay, int cuaSo, int cach, int can) {
		if (!ds.isEmpty() && nay - ds.peekLast() < cach) return false;
		ds.addLast(nay);
		while (nay - ds.peekFirst() > cuaSo) ds.removeFirst();
		if (ds.size() < can) return false;
		ds.clear();
		return true;
	}

	/** Sĩ khí còn lại: đang trong trận (đòn cuối chưa quá 600 tick) thì hao buoc; chưa vào trận thì giữ nguyên; trận đã tan mà dùng dở thì hết. */
	static long conLai(long con, long day, int tuTran, int buoc) {
		if (con <= 0) return 0;
		if (tuTran < 600) return Math.max(0, con - buoc);
		return con < day ? 0 : con;
	}
}
