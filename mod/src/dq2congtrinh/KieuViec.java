package dq2congtrinh;

import com.google.gson.JsonObject;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * Việc phải làm trong một loại công trình ("kieu" trong dq2/congtrinh). ViecCT (gói ct-viec) mở phiên khi có người vào, gọi nhịp, trao thưởng, giữ hồi mở lại;
 * mỗi kiểu chỉ viết luật chơi rồi ghi mình vào SO trong dangKy().
 */
public interface KieuViec {
	Map<String, KieuViec> SO = new ConcurrentHashMap<>();

	enum KetQua { DANG, XONG, HONG }

	/** Một công trình cụ thể trong thế giới; quay là số lần quay 90 độ theo chiều kim đồng hồ. */
	record Cho(ServerLevel w, String khoa, String ma, JsonObject o, BoundingBox hop, int quay) {
		/** Các điểm trong "moc" của tệp (be, ruong, cua, bia...), đã đổi ra toạ độ thật, giữa ô. Không có thì rỗng. */
		public List<Vec3> moc(String loai) {
			List<Vec3> ra = new ArrayList<>();
			JsonObject m = o.has("moc") ? o.getAsJsonObject("moc") : new JsonObject();
			if (!m.has(loai)) return ra;
			var kt = o.getAsJsonArray("kich_thuoc");
			for (var e : m.getAsJsonArray(loai)) {
				var a = e.getAsJsonArray();
				double[] v = doi(a.get(0).getAsDouble(), a.get(2).getAsDouble(), kt.get(0).getAsInt(), kt.get(2).getAsInt(), quay);
				ra.add(new Vec3(hop.minX() + v[0] + 0.5, hop.minY() + a.get(1).getAsDouble(), hop.minZ() + v[1] + 0.5));
			}
			return ra;
		}

		public String vung() {
			return Json2.chu(o, "vung", "phe_tich");
		}

		public Vec3 tam() {
			return new Vec3((hop.minX() + hop.maxX()) / 2.0 + 0.5, hop.minY() + 1, (hop.minZ() + hop.maxZ()) / 2.0 + 0.5);
		}
	}

	/** Ô (x, z) tính từ góc nhỏ nhất của khuôn cỡ dai x rong, sau khi khuôn quay thì nằm ở ô nào tính từ góc nhỏ nhất của hộp. Thuần. */
	static double[] doi(double x, double z, int dai, int rong, int quay) {
		return switch (Math.floorMod(quay, 4)) {
			case 1 -> new double[] {rong - 1 - z, x};
			case 2 -> new double[] {dai - 1 - x, rong - 1 - z};
			case 3 -> new double[] {z, dai - 1 - x};
			default -> new double[] {x, z};
		};
	}

	/** Bắt đầu một phiên khi người đầu tiên bước vào. */
	Phien mo(Cho c, ServerPlayer nguoiDau);

	interface Phien {
		/** Mỗi 10 tick; trong: người đang ở trong hộp. */
		KetQua nhip(int tuoi, List<ServerPlayer> trong);

		/** Người chơi bấm vào mốc thứ i đã dựng bằng ViecCT.moc(...). */
		default void bam(ServerPlayer p, int i) {}

		/** Một dòng nhắc việc cho người vừa vào. */
		String nhac();

		/** Luôn được gọi khi xong, hỏng hoặc không còn ai. */
		default void don() {}
	}
}
