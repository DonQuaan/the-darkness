package dq2coche;

import dq2nen.*;
import dqchung.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CampfireBlock;

/** Vết thương sâu: đòn cực nặng cắt tạm một phần máu tối đa; hết khi băng bằng giấy (băng cho đồng đội được nhiều hơn) hoặc nghỉ bên lửa trại. */
public final class CcVetThuongSau implements CoChe {
	private static final Identifier MA = Identifier.fromNamespaceAndPath("the-darkness", "vet_thuong_sau");
	/** Tổng vết thương sau một đòn làm mất mat máu thật; đòn nhẹ thì giữ nguyên. mauDay: máu tối đa lúc lành; tran: phần bị cắt nhiều nhất. */
	static double them(double mat, double mauDay, double daCo, double nguong, double phan, double tran) {
		return mauDay > 0 && mat >= nguong * mauDay ? Math.max(daCo, Math.min(daCo + mat * phan, tran * mauDay)) : daCo;
	}

	/** Chữa bớt; còn lại dưới nửa điểm máu thì coi như lành. */
	static double bot(double daCo, double luong) { return daCo - luong < 0.5 ? 0 : daCo - luong; }
	/** Máu mất thật của đòn vừa trúng; truoc = {máu, tick} ghi ngay trước đòn. Khác tick (đòn kết liễu trước đó không báo lại) thì bỏ. */
	static double matThat(double[] truoc, int nay, double mau) { return truoc[1] == nay ? truoc[0] - mau : 0; }
	/** Phần máu tối đa đang cắt, 0 tới tran: đổi đồ làm máu tối đa giảm thì vết cũ cũng không cắt quá trần. */
	static double phanCat(double v, double lanh, double tran) { return v > 0 && lanh > 0 ? Math.min(v / lanh, Math.min(tran, 0.9)) : 0; }

	@Override
	public void mo(KhungCoChe k) {
		double nguong = k.so("nguong", 0.35), phan = k.so("phan", 0.5), tran = k.so("tran", 0.4);
		double moiTo = k.so("bang", 3), doiBan = k.so("bang_dong_doi", 2), lua = k.so("lua_moi_giay", 1);
		int yen = k.nguyen("yen", 160), hoiBang = k.nguyen("hoi_bang", 100);
		String sau = k.khoa("sau"), cuu = k.khoa("cuu");
		k.lopDon(d -> { // ghi máu ngay trước khi đòn của quái trừ vào, để biết số máu mất thật sau giáp
			double[] t = k.nho(d.nguoi(), "truoc", () -> new double[] {0, -1});
			if (!d.nguoiDanh()) { t[0] = d.nguoi().getHealth(); t[1] = Nhip2.tick(); }
			return 1;
		});
		k.biDanh((p, doi, s, st) -> {
			double[] truoc = k.nho(p, "truoc", () -> new double[] {0, -1});
			double mat = matThat(truoc, Nhip2.tick(), p.getHealth()), cu = HoSo.docThuc(p, sau);
			truoc[1] = -1;
			double moi = them(mat, lanh(p.getAttribute(Attributes.MAX_HEALTH)), cu, nguong, phan, tran);
			if (moi <= cu || Guc.dangGuc(p) || !k.hoi(p, "vet", 100)) return;
			HoSo.ghiThuc(p, sau, moi);
			cat(p, moi, tran);
			k.nhanh(p, "Vết thương sâu, mất tạm " + (int) Math.ceil(moi) + " máu tối đa. Băng bằng giấy hoặc nghỉ bên lửa trại.", ChatFormatting.RED);
		});
		k.moiNguoi(20, p -> {
			double v = HoSo.docThuc(p, sau);
			if (v <= 0) return;
			if (Nhip2.tuGiaoChien(p) >= yen && benLua(p)) {
				v = bot(v, lua);
				HoSo.ghiThuc(p, sau, v);
				k.nhanh(p, v > 0 ? "Sưởi bên lửa, vết thương đang liền." : "Vết thương đã liền hẳn.", ChatFormatting.GREEN);
			}
			cat(p, v, tran);
		});
		k.dungMon((p, tay, mon) -> {
			if (!p.isShiftKeyDown() || !mon.is(Items.PAPER) || mon.has(DataComponents.CUSTOM_DATA) || mon.has(DataComponents.CUSTOM_NAME) || Guc.dangGuc(p)) return InteractionResult.PASS;
			ServerPlayer ai = p;
			for (ServerPlayer q : p.level().players()) if (q.isAlive() && !q.isSpectator() && q.distanceToSqr(p) <= 9 && HoSo.docThuc(q, sau) > HoSo.docThuc(ai, sau)) ai = q;
			double v = HoSo.docThuc(ai, sau);
			if (v <= 0 || !k.hoi(p, "bang", hoiBang)) return InteractionResult.PASS;
			mon.consume(1, p);
			double con = bot(v, moiTo * (ai == p ? 1 : doiBan) * (Noi.vai.vai(p).equals("te_tu") ? 1.5 : 1));
			HoSo.ghiThuc(ai, sau, con);
			cat(ai, con, tran);
			if (ai != p) HoSo.congSo(p, cuu, 1);
			k.nhanh(p, ai == p ? "Đã băng vết thương." : "Đã băng cho đồng đội.", ChatFormatting.GREEN);
			if (ai != p) k.nhanh(ai, "Đồng đội vừa băng vết thương cho bạn.", ChatFormatting.GREEN);
			return InteractionResult.SUCCESS;
		});
		k.chet(p -> { if (HoSo.docThuc(p, sau) > 0) HoSo.ghiThuc(p, sau, 0); });
		Nhip2.moiNguoi(40, p -> { if (!k.bat()) cat(p, 0, 0); }); // tắt giữa chừng thì trả lại máu tối đa, hồ sơ giữ nguyên
		k.trang("minecraft:paper", (p, man) -> {
			double dayDu = lanh(p.getAttribute(Attributes.MAX_HEALTH)), v = phanCat(HoSo.docThuc(p, sau), dayDu, tran) * dayDu;
			man.them(Khoi.dong(v > 0 ? "Vết thương đang giữ " + (int) Math.ceil(v) + " máu tối đa của bạn." : "Bạn không mang vết thương nào."));
			man.them(Khoi.dong("Băng: cúi người, cầm giấy, bấm chuột phải. Đứng sát bạn bị thương nặng hơn thì băng cho bạn ấy."));
			man.them(Khoi.dong("Nghỉ: đứng cạnh lửa trại đang cháy, không đánh nhau một lúc thì vết thương tự liền.")).them(Khoi.dong("Số lần đã băng cho đồng đội: " + HoSo.docSo(p, cuu)));
		}, (p, nut) -> {});
	}

	/** Máu tối đa khi chưa bị vết thương cắt. */
	private static double lanh(AttributeInstance a) { return a.getModifier(MA) == null ? a.getValue() : a.getValue() / (1 + a.getModifier(MA).amount()); }
	/** Đặt đúng phần máu tối đa đang bị cắt; v bằng 0 thì gỡ. */
	private static void cat(ServerPlayer p, double v, double tran) {
		var a = p.getAttribute(Attributes.MAX_HEALTH);
		if (a == null) return;
		double phan = phanCat(v, lanh(a), tran);
		if (phan > 0) {
			a.addOrUpdateTransientModifier(new AttributeModifier(MA, -phan, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
		} else if (a.hasModifier(MA)) a.removeModifier(MA);
	}

	private static boolean benLua(ServerPlayer p) {
		BlockPos o = p.blockPosition();
		return BlockPos.betweenClosedStream(o.offset(-3, -1, -3), o.offset(3, 1, 3)).map(p.level()::getBlockState)
			.anyMatch(s -> s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT));
	}
}
