package dq2raid;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Kho2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dqchung.CongTac;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Phần tính của việc giữ sân: trong hay ngoài bát giác, chọn cửa, chọn bệ, đếm lượt, rơi, đẩy, kẹt, đồ không được dùng. */
public class ThuSanRaid {
	/** Tâm như sân thật ở ô 0: giữa ô (0, 0), chỗ đứng y = 65. */
	private static final Vec3 TAM = new Vec3(0.5, 65, 0.5);
	private static final List<Vec3> CUA = List.of(new Vec3(42.5, 65, 0.5), new Vec3(0.5, 65, 42.5), new Vec3(-41.5, 65, 0.5), new Vec3(0.5, 65, -41.5));
	private static final List<Vec3> BE = List.of(new Vec3(27.5, 66, 27.5), new Vec3(-26.5, 66, 27.5), new Vec3(-26.5, 66, -26.5), new Vec3(27.5, 66, -26.5));

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		batGiac();
		roi();
		cua();
		be();
		luot();
		ket();
		do_();
		duLieu();
		khoiSan();
		danhToi();
		Kiem.xong();
	}

	private static boolean trong(double x, double z) {
		return SanRaid.trongSan(x, z, TAM, 0);
	}

	private static void batGiac() {
		Kiem.dung("tam o trong san", trong(0.5, 0.5), "");
		Kiem.dung("canh 44 o van trong, o 45 la ngoai", trong(44.9, 10.5) && !trong(45.1, 10.5), "");
		// khuôn sân có sàn ở ô 45, 46 ngay trước cửa sắt: đứng đó không được bị đẩy
		boolean hoc = true;
		for (int d : new int[] {45, 46}) for (int l = -3; l <= 3; l++) hoc &= trong(0.5 + d, 0.5 + l) && trong(0.5 - d, 0.5 + l) && trong(0.5 + l, 0.5 + d) && trong(0.5 + l, 0.5 - d);
		Kiem.dung("bon hoc cua thuoc san", hoc, "");
		Kiem.dung("qua hoc cua la ngoai", !trong(47.5, 0.5) && !trong(45.5, 4.5) && !trong(0.5, -46.5), "");
		Kiem.dung("canh phia am cung vay", trong(-43.9, 10.5) && !trong(-44.5, 10.5), "");
		Kiem.dung("goc vat: 44 va 18 trong, 44 va 19 ngoai", trong(44.5, 18.5) && !trong(44.5, 19.5), "");
		Kiem.dung("duong cheo 31 va 31 trong, 32 va 31 ngoai", trong(31.5, 31.5) && !trong(32.5, 31.5), "");
		Kiem.dung("goc vuong cua hop 89 o la ngoai", !trong(44.5, 44.5), "");
		Kiem.dung("noi rong them thi ria tinh la trong", SanRaid.trongSan(46.5, 10.5, TAM, SanRaid.XA) && !SanRaid.trongSan(51.5, 10.5, TAM, SanRaid.XA), "");
		boolean moc = true;
		for (Vec3 v : CUA) moc &= trong(v.x, v.z);
		for (Vec3 v : BE) moc &= trong(v.x, v.z);
		Kiem.dung("cua va be cua san that deu nam trong bat giac", moc, "");
	}

	private static void roi() {
		Kiem.dung("duoi san 6 khoi moi la roi", !SanRaid.duoiSan(59, TAM) && SanRaid.duoiSan(58.9, TAM), "");
		Kiem.dung("day khuon san (y 60) khong bi coi la roi", !SanRaid.duoiSan(60, TAM), "");
		Kiem.gan("roi mat mot phan nam mau toi da", SanRaid.mauSauRoi(20, 20), 16, 1e-4);
		Kiem.gan("con it mau thi khong chet", SanRaid.mauSauRoi(3, 20), 1, 1e-4);
		Kiem.gan("con duoi mot mau thi giu nguyen, khong duoc hoi them", SanRaid.mauSauRoi(0.5f, 20), 0.5, 1e-4);
		Vec3 v = SanRaid.dayVao(new Vec3(46.5, 65, 0.5), TAM);
		Kiem.dung("day ve phia tam, nhe va hoi nhac len", v.x < 0 && Math.abs(v.z) < 1e-9 && v.y > 0 && v.length() < 0.6, v);
		Vec3 g = SanRaid.dayVao(new Vec3(-32.5, 65, -32.5), TAM);
		Kiem.dung("o goc thi day cheo vao", g.x > 0 && g.z > 0, g);
	}

	private static void cua() {
		Kiem.dung("quai ra ria dong thi ve cua dong", SanRaid.ganNhat(CUA, new Vec3(50, 65, 3)) == 0, "");
		Kiem.dung("quai roi phia bac thi ve cua bac, khong xet do cao", SanRaid.ganNhat(CUA, new Vec3(2, -20, -40)) == 3, "");
		Kiem.dung("danh sach rong thi -1", SanRaid.ganNhat(List.of(), TAM) == -1, "");
		List<Vec3> nguoi = List.of(new Vec3(-30, 65, 0));
		Kiem.dung("quai ket thi toi cua gan nguoi nhat", SanRaid.cuaGanNguoi(CUA, nguoi, TAM) == 2, SanRaid.cuaGanNguoi(CUA, nguoi, TAM));
		int khac = SanRaid.cuaGanNguoi(CUA, nguoi, CUA.get(2));
		Kiem.dung("ket ngay o cua ay thi chon cua khac", khac >= 0 && khac != 2, khac);
		Kiem.dung("chi co mot cua thi van dung no", SanRaid.cuaGanNguoi(List.of(CUA.get(0)), nguoi, CUA.get(0)) == 0, "");
		Kiem.dung("nhieu nguoi: cua sat mot nguoi thang", SanRaid.cuaGanNguoi(CUA, List.of(new Vec3(10, 65, 10), new Vec3(0, 65, 40)), TAM) == 1, "");
	}

	private static void be() {
		Kiem.dung("khong co quai thi be dau", SanRaid.beXaQuai(BE, List.of()) == 0, "");
		Kiem.dung("quai dung o be 0 thi chon be doi dien", SanRaid.beXaQuai(BE, List.of(BE.get(0))) == 2, SanRaid.beXaQuai(BE, List.of(BE.get(0))));
		List<Vec3> quai = List.of(BE.get(0), BE.get(2), BE.get(3));
		Kiem.dung("con lai mot be sach thi chon be ay", SanRaid.beXaQuai(BE, quai) == 1, SanRaid.beXaQuai(BE, quai));
	}

	private static void luot() {
		Kiem.dung("ba lan dau duoc danh tiep", SanRaid.conLuot(1) && SanRaid.conLuot(2) && SanRaid.conLuot(3), "");
		Kiem.dung("lan thu tu thi ngoi xem", !SanRaid.conLuot(4), "");
	}

	private static void ket() {
		SanRaid.Neo n = new SanRaid.Neo(TAM, 100);
		Kiem.dung("chua du 20 giay thi chua ket", !n.ket(TAM.add(1, 0, 0), 100 + SanRaid.HAN_KET - 10), "");
		Kiem.dung("du 20 giay dung quanh mot cho la ket", n.ket(TAM.add(1, 0, 0), 100 + SanRaid.HAN_KET), "");
		Kiem.dung("di xa hon 2 khoi thi tinh lai", !n.ket(TAM.add(5, 0, 0), 1000) && !n.ket(TAM.add(5, 0, 0), 1000 + SanRaid.HAN_KET - 10), "");
		Kiem.dung("dung tiep o cho moi du 20 giay thi ket", n.ket(TAM.add(5, 0, 0), 1000 + SanRaid.HAN_KET), "");
		n.trung(2000);
		Kiem.dung("vua trung nguoi thi khong ket", !n.ket(TAM.add(5, 0, 0), 2000 + SanRaid.HAN_KET - 10), "");
		n.dat(TAM, 5000);
		Kiem.dung("dat lai neo thi dem tu dau", !n.ket(TAM, 5010), "");
		// con đập lõi: nhịp nào cũng bận thì đứng bao lâu cũng không kẹt
		n.dat(TAM, 0);
		boolean yen = true;
		for (int nay = 10; nay <= 3 * SanRaid.HAN_KET; nay += 10) {
			n.ban(nay);
			yen &= !n.ket(TAM, nay);
		}
		Kiem.dung("dang ban viec cua dot thi khong ket", yen, "");
		// con đập công sự vung tay cách nhịp: nhịp không vung cũng không được tính là kẹt
		n.dat(TAM, 0);
		yen = true;
		for (int nay = 10; nay <= 3 * SanRaid.HAN_KET; nay += 10) {
			if (nay % 20 == 0) n.ban(nay);
			yen &= !n.ket(TAM, nay);
		}
		Kiem.dung("vung tay cach nhip van khong ket", yen, "");
		int thoi = 3 * SanRaid.HAN_KET;
		Kiem.dung("thoi ban thi con vai giay de danh trung", !n.ket(TAM, thoi + SanRaid.CHO_SAU_BAN - 10), "");
		Kiem.dung("thoi ban ma van dung yen thi ket", n.ket(TAM, thoi + SanRaid.CHO_SAU_BAN), "");
		n.dat(TAM, 1000);
		n.ban(1010);
		Kiem.dung("ban khong lam ket som hon han thuong", !n.ket(TAM, 1000 + SanRaid.HAN_KET - 10), "");
	}

	private static void do_() {
		Kiem.dung("khoi, duoc, xo, bat lua, cau lua, pha le, bot xuong bi cam", SanRaid.camDat(Items.STONE) && SanRaid.camDat(Items.TORCH) && SanRaid.camDat(Items.TNT)
			&& SanRaid.camDat(Items.WATER_BUCKET) && SanRaid.camDat(Items.LAVA_BUCKET) && SanRaid.camDat(Items.BUCKET) && SanRaid.camDat(Items.FLINT_AND_STEEL)
			&& SanRaid.camDat(Items.FIRE_CHARGE) && SanRaid.camDat(Items.END_CRYSTAL) && SanRaid.camDat(Items.BONE_MEAL), "");
		Kiem.dung("vu khi, do an, thuoc, cung van dung duoc", !SanRaid.camDat(Items.IRON_SWORD) && !SanRaid.camDat(Items.IRON_AXE) && !SanRaid.camDat(Items.BOW)
			&& !SanRaid.camDat(Items.SHIELD) && !SanRaid.camDat(Items.COOKED_BEEF) && !SanRaid.camDat(Items.POTION) && !SanRaid.camDat(Items.MILK_BUCKET)
			&& !SanRaid.camDat(Items.AIR), "");
	}

	private static void duLieu() {
		JsonObject o = Kho2.mot("coche", "hang_rao_san");
		Kiem.dung("co che nam trong he raid2 va khong con nhap", o != null && "raid2".equals(o.get("trong_he").getAsString()) && !o.has("nhap"), o);
		Kiem.dung("cach choi noi dung so luot", o != null && SanRaid.LUOT == 3 && o.get("cach_choi").getAsString().contains("ba lần"), "");
	}

	private static Object vo(Class<?> k) throws Exception {
		Field u = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		u.setAccessible(true);
		return ((sun.misc.Unsafe) u.get(null)).allocateInstance(k);
	}

	/** Thế giới rỗng, chỉ biết mình là chiều nào. */
	private static ServerLevel chieu(String ma) throws Exception {
		ServerLevel w = (ServerLevel) vo(ServerLevel.class);
		for (Field f : Level.class.getDeclaredFields()) if (f.getType() == ResourceKey.class && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
			f.setAccessible(true);
			f.set(w, ResourceKey.create(Registries.DIMENSION, Identifier.parse(ma)));
		}
		return w;
	}

	/** Đưa ba món qua đúng sự kiện mà game hỏi mỗi lần tính món rơi; trả số món còn lại. */
	private static int conMon(ServerLevel w, boolean tuKhoi) throws Exception {
		LootParams.Builder m = new LootParams.Builder(w);
		if (tuKhoi) m.withParameter(LootContextParams.BLOCK_STATE, Blocks.CHERRY_LEAVES.defaultBlockState());
		else m.withParameter(LootContextParams.ORIGIN, TAM);
		LootParams ts = m.create(new ContextKeySet.Builder().optional(LootContextParams.BLOCK_STATE).optional(LootContextParams.ORIGIN).build());
		var tao = LootContext.class.getDeclaredConstructors()[0]; // lối tạo công khai đòi máy chủ thật
		tao.setAccessible(true);
		LootContext c = (LootContext) tao.newInstance(ts, RandomSource.create(1), null);
		List<ItemStack> mon = new ArrayList<>(List.of(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
		LootTableEvents.MODIFY_DROPS.invoker().modifyLootTableDrops(Holder.direct(LootTable.EMPTY), c, mon);
		return mon.size();
	}

	/** Nổ không phá được khối của sân, khối vỡ vì lý do khác không rơi món; chỉ ở chiều sân và chỉ khi raid2 bật. */
	private static void khoiSan() throws Exception {
		new SanRaid().dangKy();
		ServerLevel san = chieu("thapdem:san"), ngoai = chieu("minecraft:overworld");
		BlockPos o = new BlockPos(3, 64, 3);
		CongTac.khai(List.of("raid2"));
		CongTac.dat("raid2", true);
		Kiem.dung("bat raid2: no trong san khong pha khoi", Bat.co("raid2") && Noi.chanNo(san, o), "");
		Kiem.dung("bat raid2: no ngoai san van nhu thuong", !Noi.chanNo(ngoai, o), "");
		Kiem.dung("khoi cua san vo thi khong roi mon", conMon(san, true) == 0, conMon(san, true));
		Kiem.dung("mon khong tu khoi (xac quai, ruong) trong san van con", conMon(san, false) == 3, conMon(san, false));
		Kiem.dung("khoi ngoai san vo van roi mon", conMon(ngoai, true) == 3, conMon(ngoai, true));
		CongTac.dat("raid2", false);
		Kiem.dung("tat raid2: no va mon roi trong san nhu cu", !Noi.chanNo(san, o) && conMon(san, true) == 3, conMon(san, true));
	}

	/** Đòn tới người là hết kẹt, kể cả đòn rơi vào nửa giây miễn sát thương: game hỏi ALLOW_DAMAGE trước rồi mới xét chuyện ấy. SanRaid đã đăng ký ở khoiSan. */
	private static void danhToi() throws Exception {
		Map<String, Object> nho = new HashMap<>();
		MoRaid.Tran t = (MoRaid.Tran) Proxy.newProxyInstance(ThuSanRaid.class.getClassLoader(), new Class<?>[] {MoRaid.Tran.class}, (x, h, ts) -> h.getName().equals("nho") ? nho : null);
		ServerPlayer nguoi = (ServerPlayer) vo(ServerPlayer.class);
		Skeleton cung = (Skeleton) vo(Skeleton.class), la = (Skeleton) vo(Skeleton.class);
		ten(nguoi, 1);
		ten(cung, 2);
		ten(la, 3);
		var so = SanRaid.class.getDeclaredMethod("so", MoRaid.Tran.class);
		so.setAccessible(true);
		Object s = so.invoke(null, t);
		Field f = s.getClass().getDeclaredField("neo");
		f.setAccessible(true);
		SanRaid.Neo n = new SanRaid.Neo(TAM, Nhip2.tick() - SanRaid.HAN_KET);
		@SuppressWarnings("unchecked")
		Map<UUID, SanRaid.Neo> neo = (Map<UUID, SanRaid.Neo>) f.get(s);
		neo.put(cung.getUUID(), n);
		var cu = MoRaid.cua;
		MoRaid.cua = u -> u.equals(nguoi.getUUID()) ? t : null;
		try {
			var loai = Holder.direct(new DamageType("thu", 0));
			var hoi = ServerLivingEntityEvents.ALLOW_DAMAGE.invoker();
			Kiem.dung("don cua con khac thi khong tinh cho con nay", hoi.allowDamage(nguoi, new DamageSource(loai, la), 1) && n.ket(TAM, Nhip2.tick()), "");
			Kiem.dung("ten cua no toi nguoi thi het ket, va don van di tiep", hoi.allowDamage(nguoi, new DamageSource(loai, null, cung), 1) && !n.ket(TAM, Nhip2.tick()), "");
			Kiem.dung("dung yen du han sau don ay thi van la ket", n.ket(TAM, Nhip2.tick() + SanRaid.HAN_KET), "");
		} finally {
			MoRaid.cua = cu;
		}
	}

	private static void ten(Entity e, long so) throws Exception {
		Field f = Entity.class.getDeclaredField("uuid");
		f.setAccessible(true);
		f.set(e, new UUID(9, so));
	}
}
