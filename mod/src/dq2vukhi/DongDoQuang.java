package dq2vukhi;

import dq2nen.Chu;
import dq2nen.He;
import dq2nen.Nhip2;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Dò Quặng: cầm quặng, quặng thô hay thỏi ở tay phụ rồi bấm chuột phải, cuốc chỉ đường tới mạch cùng loại gần nhất. */
public final class DongDoQuang implements Dong {
	/** ten: chữ hiện cho người chơi; do: món cầm ở tay phụ; khoi: khối quặng phải tìm. */
	record Quang(String ten, Set<String> doCam, Set<String> khoi) {}

	static final List<Quang> QUANG = List.of(
		quang("than", "coal", "coal"),
		quang("sắt", "iron", "iron_ingot raw_iron iron_nugget"),
		quang("đồng", "copper", "copper_ingot raw_copper"),
		quang("vàng", "gold", "gold_ingot raw_gold gold_nugget", "nether_gold_ore"),
		quang("đá đỏ", "redstone", "redstone"),
		quang("lưu ly", "lapis", "lapis_lazuli"),
		quang("kim cương", "diamond", "diamond"),
		quang("ngọc lục bảo", "emerald", "emerald"),
		new Quang("thạch anh", Set.of("quartz", "nether_quartz_ore"), Set.of("nether_quartz_ore")),
		new Quang("mảnh vụn cổ đại", Set.of("ancient_debris", "netherite_scrap", "netherite_ingot"), Set.of("ancient_debris")));

	/** Quét xa nhất từng này khối, và hai lượt quét của một người cách nhau ít nhất từng này tick. */
	private static final int QUET = 16, NGHI = 20;
	/** Vẽ lại vệt chỉ đường mỗi từng này tick. */
	private static final int VE = 10;

	/** Quặng thường gồm hai khối quặng đá và đá phiến; thêm liệt kê món thỏi, quặng thô và khối quặng ngoại lệ. */
	private static Quang quang(String ten, String goc, String doThem, String... khoiThem) {
		Set<String> khoi = new HashSet<>(List.of(goc + "_ore", "deepslate_" + goc + "_ore"));
		khoi.addAll(List.of(khoiThem));
		Set<String> cam = new HashSet<>(khoi);
		cam.addAll(List.of(doThem.split(" ")));
		return new Quang(ten, Set.copyOf(cam), Set.copyOf(khoi));
	}

	/** nho: [0] lượt dò, [1] tick sớm nhất được quét lại. */
	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		Quang q = loai(BuiltInRegistries.ITEM.getKey(p.getOffhandItem().getItem()).getPath());
		if (q == null) {
			Chu.nhanh(p, "Cầm quặng, quặng thô hoặc thỏi ở tay phụ để biết cần dò gì", ChatFormatting.GRAY);
			return false;
		}
		double[] n = d.nho();
		int nay = Nhip2.tick();
		if (nay < n[1]) return false;
		n[1] = nay + NGHI;
		ServerLevel w = p.level();
		Set<Block> tim = new HashSet<>();
		for (String ma : q.khoi) tim.add(BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(ma)));
		int r = Math.min(d.p().nguyen("ban_kinh"), QUET);
		BlockPos goc = p.blockPosition(), o = gan(w, goc, r, tim);
		if (o == null) {
			Chu.nhanh(p, "Không thấy mạch " + q.ten + " nào trong " + r + " khối quanh đây", ChatFormatting.GRAY);
			return false;
		}
		Chu.nhanh(p, "Mạch " + q.ten + ": " + chiDuong(o.getX() - goc.getX(), o.getY() - goc.getY(), o.getZ() - goc.getZ()), ChatFormatting.GOLD);
		DongLaoChem.tieng(w, p.position(), d, 1.2F);
		double luot = ++n[0];
		He he = d.he();
		Vec3 dich = Vec3.atCenterOf(o);
		ve(p, he, dich);
		Nhip2.lap(VE, d.p().nguyen("lau") / VE, i -> {
			// đào xong khối ấy, sang chiều khác hay dò lượt mới thì vệt cũ tắt
			if (n[0] != luot || !DongLaoChem.conDuoc(p, w) || !w.isLoaded(o) || !tim.contains(w.getBlockState(o).getBlock())) return false;
			ve(p, he, dich);
			return true;
		});
		return true;
	}

	private static @Nullable BlockPos gan(ServerLevel w, BlockPos goc, int r, Set<Block> tim) {
		BlockPos chon = null;
		double gan = r * r;
		for (BlockPos o : BlockPos.betweenClosed(goc.getX() - r, goc.getY() - r, goc.getZ() - r, goc.getX() + r, goc.getY() + r, goc.getZ() + r)) {
			double xa = o.distSqr(goc);
			// chỗ chưa nạp thì bỏ qua, không bắt thế giới nạp thêm chỉ để dò
			if (xa <= gan && w.isLoaded(o) && tim.contains(w.getBlockState(o).getBlock())) {
				chon = o.immutable();
				gan = xa;
			}
		}
		return chon;
	}

	/** Vệt hạt từ trước mặt về phía đích, chỉ người hỏi thấy. */
	static void ve(ServerPlayer p, He he, Vec3 dich) {
		if (p.connection == null) return;
		ServerLevel w = p.level();
		for (double[] c : vet(p.getX(), p.getEyeY() - 0.3, p.getZ(), dich.x, dich.y, dich.z)) w.sendParticles(p, he.hat(), true, true, c[0], c[1], c[2], 1, 0, 0, 0, 0);
	}

	// ---- tính toán, thử được ngoài game

	/** Loại quặng ứng với món cầm ở tay phụ (mã không tiền tố); null khi món ấy không chỉ tới quặng nào. */
	static @Nullable Quang loai(String mon) {
		for (Quang q : QUANG) if (q.doCam.contains(mon)) return q;
		return null;
	}

	/** Tám hướng theo độ lệch x (đông là dương) và z (nam là dương). */
	static String huong(double dx, double dz) {
		String[] ten = {"đông", "đông nam", "nam", "tây nam", "tây", "tây bắc", "bắc", "đông bắc"};
		return ten[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)];
	}

	/** Câu chỉ đường tới khối lệch {dx, dy, dz}. */
	static String chiDuong(int dx, int dy, int dz) {
		double ngang = Math.hypot(dx, dz);
		String cao = dy > 0 ? "cao hơn " + dy + " khối" : dy < 0 ? "thấp hơn " + -dy + " khối" : "ngang tầm";
		if (ngang < 1.5) return dy > 0 ? "ngay phía trên, " + cao : dy < 0 ? "ngay phía dưới, " + cao : "ngay sát bên";
		return "cách " + Math.round(ngang) + " khối về phía " + huong(dx, dz) + ", " + cao;
	}

	/** Các điểm trên đoạn từ a tới b: bắt đầu cách a 1 khối, cách nhau 0,5 khối, không đi quá 6 khối và không qua đích. */
	static List<double[]> vet(double ax, double ay, double az, double bx, double by, double bz) {
		double dx = bx - ax, dy = by - ay, dz = bz - az, dai = Math.sqrt(dx * dx + dy * dy + dz * dz);
		List<double[]> ra = new ArrayList<>();
		for (double t = 1; t <= Math.min(dai, 6); t += 0.5) ra.add(new double[] {ax + dx / dai * t, ay + dy / dai * t, az + dz / dai * t});
		return ra;
	}
}
