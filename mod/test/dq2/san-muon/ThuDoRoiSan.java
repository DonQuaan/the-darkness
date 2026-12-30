package dq2nen.mixin;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Đồ quái trong sân không được gộp với đồ người chơi. Ngoài game không gắn được mixin nên ở đây thử khai báo, hàm bị chen và chữ của thẻ;
 * việc hai chồng đứng yên khi gộp thử trong game bằng /dq20-thu-san-don. Nằm cùng gói với mixin để gọi được lớp ấy (bài thử không đi theo mod).
 */
public class ThuDoRoiSan {
	public static void main(String[] a) throws Exception {
		Kiem.moGame(); // đọc thẻ của DanSan thì lớp ấy khởi tạo, cần sổ đăng ký của game
		Path khai = Path.of(System.getProperty("dq2.res")).resolve("../../dq2.mixins.json").normalize();
		JsonObject o = JsonParser.parseString(Files.readString(khai)).getAsJsonObject();
		Kiem.dung("mixin chan gop o muc dung chung, choi don cung gan", o.get("mixins").toString().contains("\"DoQuaiGopMixin\""), o.get("mixins"));
		Class<?> mixin = DoQuaiGopMixin.class;
		var truong = Class.forName("dq2congtrinh.DanSan").getDeclaredField("DO_QUAI");
		truong.setAccessible(true);
		String the = (String) truong.get(null);
		Inject chen = mixin.getDeclaredMethod("dq2$khongTronDoQuai", ItemEntity.class, CallbackInfo.class).getAnnotation(Inject.class);
		// require = 0: game đổi tên hàm thì mixin im lặng không làm gì, nên bài này phải hỏng trước
		Kiem.dung("ham bi chen con trong game", chen.require() == 0 && ItemEntity.class.getDeclaredMethod(chen.method()[0], ItemEntity.class) != null, chen.method()[0]);
		try (InputStream lop = mixin.getResourceAsStream("DoQuaiGopMixin.class")) {
			Kiem.dung("mixin xet dung the cua do quai", new String(lop.readAllBytes(), StandardCharsets.ISO_8859_1).contains(the), the);
		}
		Kiem.xong();
	}
}
