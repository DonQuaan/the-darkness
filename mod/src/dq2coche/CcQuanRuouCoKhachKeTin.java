package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.*;
import java.util.stream.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.level.block.*;

/** Quán rượu có khách kể tin (CC-188): quầy là thùng gỗ có đèn lồng bên trên và ghế bậc thang xung quanh; khách chỉ kể chuyện đang có thật. */
public final class CcQuanRuouCoKhachKeTin implements CoChe {
	private static final String CHUA = "chua_vung_song_ngoai_san";

	/** Lượt thứ lan kể mẩu nào, xoay vòng để không kể mãi một chuyện. */
	static int chon(long lan, int so) { return so <= 0 ? -1 : (int) Math.floorMod(lan, (long) so); }
	/** Thêm dòng mới lên đầu, giữ nhiều nhất giu dòng. */
	static String nhoThem(String cu, String moi, int giu) {
		return Stream.concat(Stream.of(moi), Arrays.stream(cu.split("\n")).filter(s -> !s.isEmpty())).limit(giu).collect(Collectors.joining("\n"));
	}
	static String tinChua(String vung, int x, int z, int kho) {
		return "Chúa vùng " + vung + " đang đi tuần ở Thế giới thường, quanh toạ độ " + x + ", " + z + ". Kho chiến lợi phẩm của nó đang ở mức " + kho + ".";
	}
	@Override
	public void mo(KhungCoChe k) {
		int cach = k.nguyen("cach_tick", 6000), tran = k.nguyen("tran_gio", 6), canGhe = k.nguyen("ghe", 2);
		k.dungKhoi((p, tay, hit) -> {
			if (tay != InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty() || Guc.dangGuc(p)) return InteractionResult.PASS;
			ServerLevel w = p.level(); BlockPos den = hit.getBlockPos();
			if (!(w.getBlockState(den).getBlock() instanceof LanternBlock) || !w.getBlockState(den.below()).is(Blocks.BARREL)) return InteractionResult.PASS;
			long ghe = BlockPos.betweenClosedStream(den.below().offset(-2, 0, -2), den.below().offset(2, 0, 2)).filter(o -> w.getBlockState(o).getBlock() instanceof StairBlock).count();
			if (ghe < canGhe) k.nhanh(p, "Quầy còn trống: kê đủ " + canGhe + " ghế (bậc thang) quanh thùng.", ChatFormatting.YELLOW);
			else if (k.conHoi(p, "khach") > 0) k.nhanh(p, "Chưa có khách mới, chừng " + Math.ceilDiv(k.conHoi(p, "khach"), 1200) + " phút nữa.", ChatFormatting.GRAY);
			else goiKhach(k, p, cach, tran);
			return InteractionResult.SUCCESS;
		});
		k.trang("minecraft:barrel", (p, man) -> {
			man.them(Khoi.dong("Đặt đèn lồng lên nóc một thùng gỗ, kê " + canGhe + " bậc thang làm ghế cách thùng không quá 2 khối, rồi bấm chuột phải vào đèn bằng tay không."));
			man.them(Khoi.dong("Khách chỉ kể chuyện đang có: chúa vùng, khe nứt còn mở, công trình ở Miền Thắp Đêm.").mau("gray"));
			for (String t : HoSo.docChu(p, k.khoa("cu")).split("\n")) if (!t.isEmpty()) man.them(Khoi.muc(t).mon("minecraft:paper"));
		}, (p, nut) -> {});
	}

	/** Nơi có công trình lạ có khi phải dò vài giây: khách ngồi nghĩ, có câu trả lời mới kể, mới tính lượt. */
	private void goiKhach(KhungCoChe k, ServerPlayer p, int cach, int tran) {
		ServerLevel mien = p.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("thapdem", "mien")));
		if (mien == null) keTin(k, p, cach, tran, null);
		else if (Noi.noi.hoi(p, mien, p.blockPosition(), "", (q, o) -> { if (k.bat() && !Guc.dangGuc(q)) keTin(k, q, cach, tran, o); }))
			Chu.nhanh(p, "Khách kéo ghế ngồi, nhấp một ngụm rồi ngẫm nghĩ...", ChatFormatting.GRAY);
	}
	private void keTin(KhungCoChe k, ServerPlayer p, int cach, int tran, BlockPos congTrinh) {
		List<String> tin = thuThap(congTrinh);
		if (tin.isEmpty()) {
			k.hoi(p, "khach", 600);
			Chu.chat(p, "Khách ngồi một lúc rồi bảo dạo này yên ắng, chẳng có gì đáng kể.", ChatFormatting.GRAY);
		} else if (k.tranGio(p, "tin", 1, tran) == 0) {
			k.hoi(p, "khach", 1200);
			k.nhanh(p, "Giờ chơi này khách đã kể hết chuyện rồi.", ChatFormatting.GRAY);
		} else ke(k, p, cach, tin);
	}
	private void ke(KhungCoChe k, ServerPlayer p, int cach, List<String> tin) {
		k.hoi(p, "khach", cach);
		String t = tin.get(chon(HoSo.congSo(p, k.khoa("lan"), 1) - 1, tin.size()));
		HoSo.ghiChu(p, k.khoa("cu"), nhoThem(HoSo.docChu(p, k.khoa("cu")), t, 5));
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 0.8f, 1f);
		Chu.chat(p, "Một khách ghé quầy kể: " + t, ChatFormatting.GOLD);
	}
	/** congTrinh: nơi trong Miền Thắp Đêm người này chưa tìm ra, null khi không biết nơi nào. */
	private List<String> thuThap(BlockPos congTrinh) {
		List<String> ra = new ArrayList<>();
		if (Bat.co("cc." + CHUA)) {
			JsonObject so = SoTG.so("cc_" + CHUA); // sổ thế giới của cơ chế chúa vùng
			if (so.has("id") && so.has("cuoi")) {
				BlockPos c = BlockPos.of(so.get("cuoi").getAsLong()); ra.add(tinChua(Vung.ten(Json2.chu(so, "vung", "")), c.getX(), c.getZ(), Json2.nguyen(so, "kho", 0)));
			}
		}
		BlockPos khe = CcKheNutBongToi.dangMo;
		if (khe != null) ra.add("Khe nứt bóng tối còn mở ở Thế giới thường, quái của nó lởn vởn quanh toạ độ " + khe.getX() + ", " + khe.getZ() + ".");
		if (congTrinh != null) ra.add("Ở Miền Thắp Đêm có một công trình bạn chưa tìm ra, quanh toạ độ " + congTrinh.getX() + ", " + congTrinh.getZ() + ".");
		return ra;
	}
}
