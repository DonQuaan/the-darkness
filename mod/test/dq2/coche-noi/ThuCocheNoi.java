package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.loi.TranGio;
import dq2nen.mixin.ItemEntity2Accessor;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Chỗ nối với bản sửa đồ ném ra: máy gom hộ khi đào chỉ được lấy món khối vừa nhả. */
public class ThuCocheNoi {
	public static void main(String[] a) throws Exception {
		Kiem.dung("do khoi vua nha thi gom", CcCongCuCoPham.vuaRoi(2, false, 8) && CcCongCuCoPham.vuaRoi(0, false, 10) && CcCongCuCoPham.vuaRoi(3, false, 0), "");
		Kiem.dung("do co nguoi nem thi de yen", !CcCongCuCoPham.vuaRoi(2, true, 8) && !CcCongCuCoPham.vuaRoi(2, true, 0), "");
		Kiem.dung("do nguoi vua chet (cho nhat 40, hai tick sau con 38) thi de yen", !CcCongCuCoPham.vuaRoi(2, false, 38) && !CcCongCuCoPham.vuaRoi(2, false, 11), "");
		Kiem.dung("chong cu vua gop mon moi van la chong cu", !CcCongCuCoPham.vuaRoi(45, false, 8) && !CcCongCuCoPham.vuaRoi(4, false, 8), "");
		Kiem.dung("ba lo roi ngay cho nguoi chet (cho nhat 10) nhan ra nho xac", CcCongCuCoPham.sanXac(0, 0, 0) && CcCongCuCoPham.sanXac(0.2, 0.4, -0.2), "");
		Kiem.dung("khoi vo canh xac mot o van la do cua khoi", !CcCongCuCoPham.sanXac(0.75, 0.5, 0) && !CcCongCuCoPham.sanXac(0, 0.5, -1) && !CcCongCuCoPham.sanXac(0, -2, 0), "");
		cuaDoRoi();
		// dungLai lấy min(mỗi lần, số còn trong giờ): phải đúng bằng số mà tranGio sẽ cho
		long[] cu = {0, TranGio.moi(0, 7, 590), TranGio.moi(0, 7, 600), TranGio.moi(0, 6, 600)};
		int[] can = {64, 10, 0, 64};
		for (int i = 0; i < cu.length; i++) Kiem.gan("xem tran gio con lai " + i, Math.min(64, TranGio.duoc(cu[i], 7, 600, 600)), can[i], 0);
		Kiem.xong();
	}

	/** Cửa đọc và gộp đồ rơi của 2.0: gắn ở cả hai bên, trỏ đúng trường và hàm của game (sai tên thì server không lên được). */
	private static void cuaDoRoi() throws Exception {
		Path khai = Path.of(System.getProperty("dq2.res")).resolve("../../dq2.mixins.json").normalize();
		JsonObject o = JsonParser.parseString(Files.readString(khai)).getAsJsonObject();
		Kiem.dung("cua do roi o muc dung chung, choi don cung gan", o.get("mixins").toString().contains("\"ItemEntity2Accessor\""), o.get("mixins"));
		String truong = ItemEntity2Accessor.class.getDeclaredMethod("dq2$choNhat").getAnnotation(Accessor.class).value();
		Kiem.dung("so tick cho nhat la truong int cua game", ItemEntity.class.getDeclaredField(truong).getType() == int.class, truong);
		String ham = ItemEntity2Accessor.class.getDeclaredMethod("dq2$gop", ItemEntity.class).getAnnotation(Invoker.class).value();
		Kiem.dung("duong gop la ham cua game", ItemEntity.class.getDeclaredMethod(ham, ItemEntity.class).getReturnType() == void.class, ham);
	}
}
