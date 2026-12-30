package dq2nen;

import chung.Kiem;
import com.google.common.collect.ImmutableList;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.LenhChoi;
import dqchung.Man;
import dqquai.XepHang;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;

/** Chơi đơn: báo sang ngày, móc thay da quái sinh tự nhiên, nút "Giờ làm gì?" chỉ hiện khi có màn viec. */
public class ThuNen8 {
	/** Thế giới giả: cấp phát thẳng nên hàm tạo không chạy, chỉ trả lời hai câu bài này hỏi. */
	private static final class TheGioi extends ServerLevel {
		MinecraftServer may;
		long gio;

		private TheGioi() {
			super(null, null, null, null, null, null, null, false);
		}

		@Override
		public MinecraftServer getServer() {
			return may;
		}

		@Override
		public long getOverworldClockTime() {
			return gio;
		}
	}

	private static Object vo(Class<?> k) throws Exception {
		Field u = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		u.setAccessible(true);
		return ((sun.misc.Unsafe) u.get(null)).allocateInstance(k);
	}

	private static void dat(Class<?> k, String ten, Object vao, Object gi) throws Exception {
		Field f = k.getDeclaredField(ten);
		f.setAccessible(true);
		f.set(vao, gi);
	}

	/** GameTestServer đại diện cho server trong game (isDedicatedServer trả false), DedicatedServer cho server riêng. */
	private static MinecraftServer may(Class<?> k, ServerLevel w) throws Exception {
		MinecraftServer s = (MinecraftServer) vo(k);
		dat(MinecraftServer.class, "levels", s, Map.of(Level.OVERWORLD, w));
		return s;
	}

	/** Một tick thật của Nhip2, lúc đồng hồ overworld đang ở ngày ấy. */
	private static void nhip(MinecraftServer s, TheGioi w, long ngay, int tickTrongNgay) {
		w.gio = ngay * 24000 + tickTrongNgay;
		ServerTickEvents.END_SERVER_TICK.invoker().onEndTick(s);
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		TheGioi w = (TheGioi) vo(TheGioi.class);
		MinecraftServer don = may(GameTestServer.class, w), rieng = may(DedicatedServer.class, w);
		Kiem.dung("hai server giả đúng loại", !don.isDedicatedServer() && rieng.isDedicatedServer(), "");

		sangNgay(w, don, rieng);
		thayDa(w, don, rieng);
		mixin();
		nutViec();
		Kiem.xong();
	}

	static void sangNgay(TheGioi w, MinecraftServer don, MinecraftServer rieng) {
		Nhip2.dangKy();
		List<Long> nghe = new ArrayList<>();
		Nhip2.NGAY_MOI.add((s, n) -> nghe.add(n));

		nhip(don, w, 5, 100);
		Kiem.dung("tick đầu của thế giới không báo sang ngày", nghe.isEmpty(), nghe);
		nhip(don, w, 5, 101);
		nhip(don, w, 5, 23999);
		Kiem.dung("cùng một ngày không báo", nghe.isEmpty(), nghe);
		nhip(don, w, 6, 0);
		nhip(don, w, 6, 1);
		nhip(don, w, 6, 500);
		Kiem.dung("sang ngày báo đúng một lần", nghe.equals(List.of(6L)), nghe);
		nhip(don, w, 9, 5);
		nhip(don, w, 9, 6);
		Kiem.dung("nhảy nhiều ngày cũng một lần, đúng số ngày mới", nghe.equals(List.of(6L, 9L)), nghe);
		nhip(don, w, 2, 0);
		Kiem.dung("chỉnh giờ lùi không báo", nghe.equals(List.of(6L, 9L)), nghe);
		nhip(don, w, 3, 0);
		Kiem.dung("sau khi lùi, sang ngày lại được báo", nghe.equals(List.of(6L, 9L, 3L)), nghe);

		nghe.clear();
		for (int n = 10; n < 14; n++) nhip(rieng, w, n, 0);
		Kiem.dung("server riêng không báo qua đường này", nghe.isEmpty(), nghe);

		ServerLifecycleEvents.SERVER_STOPPED.invoker().onServerStopped(don);
		nhip(don, w, 100, 0);
		Kiem.dung("thế giới mở sau: tick đầu không báo dù số ngày lớn hơn", nghe.isEmpty(), nghe);
		nhip(don, w, 101, 0);
		Kiem.dung("thế giới mở sau vẫn báo ngày kế", nghe.equals(List.of(101L)), nghe);
	}

	static void thayDa(TheGioi w, MinecraftServer don, MinecraftServer rieng) throws Exception {
		Mob xac = (Mob) vo(Zombie.class), cuoi = (Mob) vo(Zombie.class);
		for (Mob m : List.of(xac, cuoi)) dat(Entity.class, "level", m, w);
		dat(Entity.class, "passengers", xac, ImmutableList.of(cuoi));
		dat(Entity.class, "passengers", cuoi, ImmutableList.of());
		Consumer<Mob> cu = XepHang.truocHang;
		List<Mob> goi = new ArrayList<>();
		XepHang.truocHang = goi::add;
		try {
			w.may = don;
			boolean tra = Nhip2.sinhDon(xac) == xac;
			// so bằng ==: Entity.equals so id, hai con cấp phát thẳng cùng id 0
			Kiem.dung("chơi đơn: móc trước hạng chạy cho cả con và con cưỡi", tra && goi.size() == 2 && goi.get(0) == xac && goi.get(1) == cuoi, goi.size());
			goi.clear();
			w.may = rieng;
			Kiem.dung("server riêng: không gọi móc, trả đúng con cũ", Nhip2.sinhDon(xac) == xac && goi.isEmpty(), goi.size());
			dat(Entity.class, "level", xac, null);
			w.may = don;
			Kiem.dung("không ở ServerLevel: không gọi móc", Nhip2.sinhDon(xac) == xac && goi.isEmpty(), goi.size());
		} finally {
			XepHang.truocHang = cu;
		}
	}

	static void mixin() throws Exception {
		Path mod = Path.of(System.getProperty("dq2.res")).getParent().getParent();
		JsonObject o = JsonParser.parseString(Files.readString(mod.resolve("dq2.mixins.json"))).getAsJsonObject();
		String chung = String.valueOf(o.get("mixins")), chiServer = String.valueOf(o.get("server"));
		for (String ten : List.of("SinhDonMixin", "SinhRiengDonMixin")) {
			Kiem.dung(ten + " nằm ở mục dùng chung và có tệp nguồn", chung.contains('"' + ten + '"') && !chiServer.contains(ten)
				&& Files.exists(mod.resolve("src/dq2nen/mixin/" + ten + ".java")), chung);
		}
		// require = 0 nên gắn trượt thì không ai báo: ai đổi chỗ gắn của mixin server riêng thì phải đổi cả ở đây
		for (String[] cap : new String[][] {{"SinhDonMixin", "NaturalSpawnerMixin"}, {"SinhRiengDonMixin", "SinhRiengMixin"}}) {
			String don = choGan(mod.resolve("src/dq2nen/mixin/" + cap[0] + ".java")), rieng = choGan(mod.resolve("src/dqquai/mixin/" + cap[1] + ".java"));
			Kiem.dung(cap[0] + " gắn cùng chỗ với " + cap[1], don.equals(rieng) && don.contains("addFreshEntityWithPassengers"), don.equals(rieng) ? "" : don + " khác " + rieng);
		}
	}

	/** Lớp đích, method và at của một mixin; bỏ khoảng trắng và require. */
	private static String choGan(Path tep) throws Exception {
		String s = Files.readString(tep).replaceAll("\\s+", "").replaceAll("require=\\d+,", "");
		return s.substring(s.indexOf("@Mixin("), s.indexOf("abstractclass")) + s.substring(s.indexOf("@ModifyArg("), s.indexOf("private"));
	}

	static void nutViec() throws Exception {
		Method muc = So2.class.getDeclaredMethod("muc");
		muc.setAccessible(true);
		String nut = "\"id\":\"viec\"";
		String chuaCo = ((Man) muc.invoke(null)).json();
		Kiem.dung("chưa có màn viec thì không có nút Giờ làm gì", !LenhChoi.co("viec") && !chuaCo.contains(nut), chuaCo);
		LenhChoi.dang("viec", (p, x) -> {});
		String daCo = ((Man) muc.invoke(null)).json();
		Kiem.dung("có màn viec thì nút hiện", daCo.contains(nut) && daCo.contains("Giờ làm gì?"), daCo);
	}
}
