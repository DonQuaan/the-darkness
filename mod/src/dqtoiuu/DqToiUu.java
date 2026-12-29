package dqtoiuu;

import dqchung.SuatTai;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import dqchung.CongTac;
import dqchung.DungMay;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.frog.Tadpole;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.level.NaturalSpawner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Van số quái: khi trung bình một tick quá NANG ms thì bớt dần số quái được phép sinh tự nhiên (quái đang có tự tan theo luật thường của game),
 * nhẹ lại thì mở dần về như cũ. Van đã xuống đáy mà vẫn nặng
 * thì tầm mô phỏng (simulation distance) bớt 1 chunk cho tới khi nhẹ lại. Bình thường van mở hết, không đổi gì.
 * Người đứng máy ăn quái (máy quái, slime) được miễn van; quanh người đứng máy khác thì quái tự nhiên chỉ sinh vài con (công tắc "g5.itquai").
 * Công tắc "toiuu" tắt thì các chỗ tối ưu cho Ender Zoology, Lootr, Lost Relics, Fighting Styles chạy như mod gốc, thú ở xa, đồ rơi nằm yên
 * và việc thử sinh dơi, cá chạy như game gốc.
 * Mốc "nhẹ lại" là 38 ms (công tắc "g5.van" tắt thì về 34 như cũ). "/toiuu khoa" giữ van mở hết để đo máy farm, "/toiuu tha" trả lại.
 */
public final class DqToiUu implements DedicatedServerModInitializer {
	static final Logger LOG = LoggerFactory.getLogger("dqtoiuu");
	private static final double NANG = 42, NHE = 38, NHE_CU = 34;
	private static final int DAY = 25, NHIP = 60; // DAY: không bớt xuống dưới chừng này con mỗi 289 chunk (khoảng một người chơi)
	/** Số quái cho phép trên mỗi 289 chunk; vô hạn = không can thiệp. */
	private static volatile double muc = Double.POSITIVE_INFINITY;
	private static double dangCo;
	private static double ms;
	private static int nhipSinh;
	private static volatile int tamGoc; // 0 = chưa bớt tầm mô phỏng
	private static int lau; // số nhịp liên tiếp ở đáy mà vẫn nặng (dương) hoặc đã nhẹ hẳn (âm)
	private static int choTra = 20; // số nhịp phải nhẹ liên tiếp mới trả tầm mô phỏng: một phút, gấp đôi mỗi lần trả xong lại phải bớt
	private static int tuTra = Integer.MAX_VALUE; // số nhịp từ lần trả gần nhất
	private static boolean chanXa; // lượt sinh đang xét: van đang chặn, chỉ quanh người đứng máy ăn quái mới được sinh
	private static boolean khoa; // không lưu: khởi động lại là về thường
	private static boolean chanNhip; // trong nhịp này có lần nào quái bị chặn không
	private static volatile boolean daChan; // kết quả của nhịp trước

	@Override
	public void onInitializeServer() {
		ServerTickEvents.END_SERVER_TICK.register(DqToiUu::tick);
		// mod khác hỏi qua ObjectShare thì không cần jar này lúc biên dịch (trang quản trị)
		FabricLoader.getInstance().getObjectShare().put("dqtoiuu:dangKhep", (BooleanSupplier) DqToiUu::dangKhep);
		FabricLoader.getInstance().getObjectShare().put("dqtoiuu:muc", (DoubleSupplier) DqToiUu::muc);
		CommandRegistrationCallback.EVENT.register((d, ctx, env) -> d.register(Commands.literal("toiuu").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.executes(c -> {
				c.getSource().sendSuccess(() -> Component.literal(trangThai()), false);
				return 1;
			})
			.then(Commands.literal("khoa").executes(c -> {
				khoaVan(c.getSource().getServer(), true);
				c.getSource().sendSuccess(() -> Component.literal("Đã khoá van mở hết. " + trangThai()), true);
				return 1;
			}))
			.then(Commands.literal("tha").executes(c -> {
				khoaVan(c.getSource().getServer(), false);
				c.getSource().sendSuccess(() -> Component.literal("Đã thả van. " + trangThai()), true);
				return 1;
			}))));
		KhoKhuon.dangKy();
		TuKiemToiUu.khoiDong();
	}

	/** Server có đang thật sự ra ít quái không: nhịp vừa qua van có chặn quái, hoặc tầm mô phỏng đang bị bớt. Van đang nới dần mà chưa chặn ai thì không tính. */
	public static boolean dangKhep() {
		return daChan || tamGoc > 0;
	}

	/** Số quái tự nhiên cho phép mỗi người (tính trên 289 chunk); vô hạn = van mở hết. */
	public static double muc() {
		return muc;
	}

	static void khoaVan(MinecraftServer s, boolean moi) {
		khoa = moi;
		if (!moi) return;
		muc = Double.POSITIVE_INFINITY;
		daChan = chanNhip = false;
		lau = 0;
		var ds = s.getPlayerList();
		// trả tầm mô phỏng ngay, nếu không số đo nhẹ giả; trang quản trị đã đổi số khác thì giữ số đó
		if (tamGoc > 0 && ds.getSimulationDistance() == tamGoc - 1) ds.setSimulationDistance(tamGoc);
		tamGoc = 0;
	}

	private static double nguongNhe() {
		return CongTac.bat("g5.van") ? NHE : NHE_CU;
	}

	static String trangThai() {
		return String.format(Locale.ROOT, "%.1f ms mỗi tick; quái tự nhiên %.0f con mỗi người; van %s", ms, dangCo, khoa ? "khoá mở" : muc == Double.POSITIVE_INFINITY ? "mở hết" : String.format(Locale.ROOT, "đang giữ ở %.0f", muc)) + (tamGoc > 0 ? "; tầm mô phỏng tạm bớt 1 (gốc " + tamGoc + ")" : "")
			+ (ChanSap.tong() > 0 ? "; đã chặn " + ChanSap.tong() + " lần lỗi, " + ChanSap.dungHan() + " vật đang cho đứng yên (xem log [ChanSap])" : "");
	}

	private static void tick(MinecraftServer s) {
		nhipSinh++; // theo tick chứ không theo lần gọi: mỗi tick gọi một lần cho từng thế giới
		if (s.getTickCount() % NHIP == 0) nhip(s, SuatTai.nhipNs(s) / 1e6);
	}

	/** Một nhịp chỉnh van theo thời gian tick trung bình. */
	static void nhip(MinecraftServer s, double msNay) {
		ms = msNay;
		daChan = chanNhip;
		chanNhip = false;
		if (khoa) {
			dangCo = 0;
			return;
		}
		double cu = muc;
		if (ms > NANG && s.getTickCount() > 400) muc = Math.max(DAY, Math.min(muc, dangCo) * 0.88);
		else if (ms < nguongNhe() && muc != Double.POSITIVE_INFINITY && (muc *= 1.08) > 230) muc = Double.POSITIVE_INFINITY;
		if (cu == Double.POSITIVE_INFINITY != (muc == Double.POSITIVE_INFINITY)) LOG.info("Van quái: {}", trangThai());
		dangCo = 0;
		tam(s);
	}

	private static void tam(MinecraftServer s) {
		var ds = s.getPlayerList();
		int nay = ds.getSimulationDistance();
		if (tamGoc > 0 && nay != tamGoc - 1) tamGoc = 0; // trang quản trị vừa đổi: theo số mới
		boolean nang = tamGoc == 0 && muc <= DAY && ms > NANG && nay > 4;
		boolean nhe = tamGoc > 0 && ms < nguongNhe();
		if (tuTra < Integer.MAX_VALUE) tuTra++;
		lau = nang ? Math.max(lau, 0) + 1 : nhe ? Math.min(lau, 0) - 1 : 0;
		if (lau >= 5) {
			choTra = tuTra < 200 ? Math.min(choTra * 2, 200) : 20; // vừa trả trong 10 phút mà lại nặng: lần sau đợi lâu hơn
			tamGoc = nay;
			ds.setSimulationDistance(nay - 1);
		} else if (lau <= -choTra) {
			ds.setSimulationDistance(tamGoc);
			tamGoc = 0;
			tuTra = 0;
		} else return;
		lau = 0;
		LOG.info("Tầm mô phỏng: {}", trangThai());
	}

	/** Gọi mỗi tick cho từng thế giới, ngay sau khi game chọn xong nhóm được sinh. */
	public static List<MobCategory> loc(NaturalSpawner.SpawnState st, List<MobCategory> ds) {
		int chunk = st.getSpawnableChunkCount();
		if (chunk <= 0) return ds;
		return loc(st.getMobCategoryCounts().getOrDefault(MobCategory.MONSTER, 0) * 289.0 / chunk, ds);
	}

	static List<MobCategory> loc(double co, List<MobCategory> ds) {
		if (co > dangCo) dangCo = co;
		chanXa = false;
		if (co >= muc && ds.contains(MobCategory.MONSTER)) {
			chanNhip = true;
			if (DungMay.coMayQuai()) chanXa = true;
			else ds.remove(MobCategory.MONSTER);
		}
		return ds;
	}

	/** Quanh người này còn được sinh thêm nhóm này không, sau khi game đã đồng ý. dem: số con nhóm đó đang tính cho họ. */
	public static boolean choSinh(ServerPlayer p, MobCategory nhom, int dem) {
		if (nhom == MobCategory.MONSTER && chanXa && !DungMay.canQuai(p)) return false;
		// người đứng máy không đi săn: dơi, cá, mực, vịt quanh họ khỏi sinh; quái thì 12 con, trừ khi máy ăn quái. Thú nuôi được (CREATURE) để nguyên
		if (nhom == MobCategory.MONSTER) return dem < 12 || !DungMay.itQuai(p);
		return nhom.isPersistent() || !DungMay.itQuai(p) && !DungMay.canQuai(p);
	}

	/**
	 * Dơi, cá, mực, vịt, rồng nhỏ: mỗi chunk chỉ thử sinh 1 trong 4 tick, các chunk so le nhau. Vùng đất không có chúng thì game vẫn thử ở mọi
	 * chunk mọi tick và luôn trượt, đo được khoảng 9 ms. Quái và thú nuôi (thú vốn chỉ thử 20 giây một lần) giữ nguyên.
	 */
	public static boolean toiLuot(MobCategory nhom, long chunkX, long chunkZ) {
		return nhom == MobCategory.MONSTER || nhom.isPersistent() || (chunkX + 2 * chunkZ + nhipSinh & 3) == 0 || !CongTac.bat("toiuu");
	}

	/** Chỗ này cách mọi người chơi hơn 48 khối. */
	static boolean xaNguoi(Entity e) {
		for (ServerPlayer p : ((ServerLevel) e.level()).players()) if (!p.isSpectator() && p.distanceToSqr(e) < 48 * 48) return false;
		return true;
	}

	/**
	 * Thú, chim, cá ở xa mọi người, đang không làm gì đáng kể: chạy 1 trong 4 tick. Quái, dân làng, golem, thú đã thuần, có tên, có dây buộc, đang
	 * bị cưỡi, đang đánh nhau, còn nhỏ hay vừa phối giống thì chạy đủ; ong, cừu đã xén, tatu, nòng nọc, allay, vịt và ngỗng cũng vậy để trại ở xa vẫn ra đồ đúng nhịp.
	 */
	public static boolean boLuot(Entity e) {
		if (!(e instanceof Mob m) || !((Xa) m).dqtoiuu$xa() || (m.level().getGameTime() + m.getId() & 3) == 0) return false;
		if (m instanceof Chicken g && g.eggTime > 1) g.eggTime--; // gà vẫn đẻ đúng giờ
		return true;
	}

	/** Xét lại mỗi giây xem con này có được chạy thưa không. */
	public static boolean chayThua(Mob m) {
		MobCategory c = m.getType().getCategory();
		return c != MobCategory.MONSTER && c != MobCategory.MISC && CongTac.bat("toiuu") && m.getTarget() == null && !m.isPassenger() && !m.isVehicle() && !m.isLeashed()
			&& !m.hasCustomName() && m.hurtTime == 0 && !(m instanceof OwnableEntity o && o.getOwnerReference() != null) && !(m instanceof AgeableMob a && a.getAge() != 0) && !(m instanceof Animal n && n.isInLove())
			&& !(m instanceof Bee || m instanceof Armadillo || m instanceof Tadpole || m instanceof Allay || "untitledduckmod".equals(EntityType.getKey(m.getType()).getNamespace()) || m instanceof Sheep c2 && c2.isSheared()) && xaNguoi(m);
	}

	/** Lấy dần từng phần tử tới khi quá hạn tính từ phần tử đầu; phần tử đầu luôn được lấy. */
	public static <T> java.util.stream.Stream<T> trongHan(java.util.stream.Stream<T> ds, long ns) {
		long[] han = {0};
		return ds.takeWhile(x -> {
			long nay = System.nanoTime();
			if (han[0] == 0) han[0] = nay + ns;
			return nay < han[0];
		});
	}
}
