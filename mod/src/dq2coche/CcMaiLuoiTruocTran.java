package dq2coche;

import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** Mài lưỡi: ngồi bấm vào đá mài trước trận thì vài đòn tay kế tiếp mang một hiệu ứng nhẹ do người chơi chọn. */
public final class CcMaiLuoiTruocTran implements CoChe {
	static final List<String> KIEU = List.of("sac", "nang", "sang");
	private static final List<String> TEN = List.of("Mài sắc: đòn làm quái chậm lại", "Mài nặng: đòn làm quái yếu đi", "Mài sáng: đòn làm quái phát sáng, dễ theo dấu");

	@Override
	public void mo(KhungCoChe k) {
		int don = Math.max(1, k.nguyen("don", 12)), gio = k.nguyen("gio", 6), giay = k.nguyen("giay", 3), nghi = k.nguyen("nghi", 100);
		k.dungKhoi((p, tay, o) -> {
			ItemStack s = p.getMainHandItem();
			if (tay != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || Guc.dangGuc(p) || !laVuKhi(s) || !p.level().getBlockState(o.getBlockPos()).is(Blocks.GRINDSTONE)) return InteractionResult.PASS;
			int con = dau(s).equals(HoSo.docChu(p, k.khoa("mon"))) ? (int) HoSo.docSo(p, k.khoa("don")) : 0;
			String vuong = vuong(Nhip2.tuGiaoChien(p), nghi, con, don);
			if (vuong == null && (s.is(Items.BOW) || s.is(Items.CROSSBOW))) vuong = "Cung và nỏ không có lưỡi để mài.";
			if (vuong == null && k.tranGio(p, "mai", 1, gio) == 0) vuong = "Giờ này mài đủ rồi, chơi thêm một lát đá mài mới ăn thép.";
			if (vuong != null) k.nhanh(p, vuong, ChatFormatting.YELLOW);
			else {
				HoSo.ghiSo(p, k.khoa("don"), don);
				HoSo.ghiChu(p, k.khoa("mon"), dau(s));
				p.level().playSound(null, o.getBlockPos(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 1, 1.2f);
				k.nhanh(p, "Đã " + TEN.get(chon(p, k)).split(":")[0].toLowerCase() + ": " + don + " đòn tay tới mang hiệu ứng.", ChatFormatting.GREEN);
			}
			// chưa mài thì nhường cú bấm cho việc khác của đá mài (trạm sửa đồ dùng cùng thao tác)
			return vuong == null ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
		k.danhTrung((p, e, nguon, st) -> {
			long con = HoSo.docSo(p, k.khoa("don"));
			if (con <= 0 || nguon.getDirectEntity() != p || !dau(p.getMainHandItem()).equals(HoSo.docChu(p, k.khoa("mon"))) || !k.hoi(p, "don", 5)) return;
			var loai = switch (chon(p, k)) { case 1 -> MobEffects.WEAKNESS; case 2 -> MobEffects.GLOWING; default -> MobEffects.SLOWNESS; };
			e.addEffect(new MobEffectInstance(loai, giay * 20, 0), p);
			HoSo.ghiSo(p, k.khoa("don"), con - 1);
			if (con == 1) k.nhanh(p, "Lưỡi đã cùn. Ghé đá mài trước trận sau.", ChatFormatting.GRAY);
		});
		k.trang("minecraft:grindstone", (p, man) -> {
			man.them(Khoi.dong("Cúi người, cầm vũ khí đánh gần, bấm chuột phải vào đá mài. Mỗi lần mài được " + don + " đòn tay, không mài giữa trận."));
			man.them(Khoi.dong("Còn " + HoSo.docSo(p, k.khoa("don")) + " đòn trên món đã mài. Chọn kiểu cho hợp trận sắp đánh:"));
			for (int i = 0; i < KIEU.size(); i++) man.them(Khoi.muc(TEN.get(i)).mau(i == chon(p, k) ? "green" : "gray").nut("kieu:" + KIEU.get(i), i == chon(p, k) ? "Đang chọn" : "Chọn"));
		}, (p, nut) -> {
			if (nut.startsWith("kieu:") && KIEU.contains(nut.substring(5))) HoSo.ghiChu(p, k.khoa("kieu"), nut.substring(5));
			k.moTrang(p);
		});
	}

	private static int chon(ServerPlayer p, KhungCoChe k) {
		return Math.max(0, KIEU.indexOf(HoSo.docChu(p, k.khoa("kieu"))));
	}

	/** Lý do chưa mài được, null là mài được. tuDanh: số tick từ lần giao chiến cuối; con: đòn mài còn lại trên món này. */
	static String vuong(int tuDanh, int nghi, int con, int don) {
		if (tuDanh < nghi) return "Đang giao chiến, lùi ra một chút rồi mài.";
		return con >= don ? "Lưỡi còn sắc nguyên, đánh bớt rồi hãy mài." : null;
	}

	/** Dấu để đòn mài đi theo đúng loại món đã mài. */
	private static String dau(ItemStack s) {
		return s.getItem() + "|" + Mon2.ma(s);
	}

	/** Kiếm, rìu, thương, đinh ba, chuỳ, hoặc vũ khí của một vai. */
	static boolean laVuKhi(ItemStack s) {
		return !s.isEmpty() && (s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES) || s.is(ItemTags.SPEARS) || s.is(Items.TRIDENT) || s.is(Items.MACE) || !Mon2.vai(s).isEmpty());
	}
}
