package dq2quai;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.behavior.AnimalPanic;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.spider.CaveSpider;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.phys.Vec3;

/** Khung quái: mọi loài trong dữ liệu dựng được chỉ số và đồ mặc, luật nhân hệ số chịu đòn, chia lượt, luật thưởng. */
public class ThuQuaiKhung {
	/** Nết giả: chịu đòn theo số cho sẵn, hoặc ném lỗi. */
	private record Gia(double chiu, boolean loi) implements Net {
		@Override
		public void nhip(Con c, int nay) {}

		@Override
		public double chiu(Con c, DamageSource s) {
			if (loi) throw new IllegalStateException("net gia hong");
			return chiu;
		}
	}

	private static SoQuai.Gan gan(String ma, double chiu, boolean loi) {
		return new SoQuai.Gan(ma, new Gia(chiu, loi), null);
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		// thành phần mặc định của món do server gắn lúc mở thế giới; ngoài game phải gắn tay mới dựng được món
		BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup()).forEach(x -> x.apply());
		Kiem.moKho();
		moiLoai();
		docLoai();
		chiu();
		luot();
		khongGolem();
		linhTinh();
		nghiVaConPhu();
		giuHoa();
		boNe();
		boHoang();
		nhamVaQuen();
		khungChi();
		deTrungLap();
		echAnMoi();
		mucXo();
		Kiem.xong();
	}

	@SuppressWarnings("unchecked")
	private static void moiLoai() {
		Map<String, JsonObject> kho = Kho2.tatCa("quai");
		List<String> hong = new ArrayList<>(), saiSo = new ArrayList<>(), thieuDanh = new ArrayList<>(), saiDo = new ArrayList<>(), coGiap = new ArrayList<>();
		Set<String> thieuMau = new TreeSet<>();
		int net = 0, mac = 0;
		for (var e : kho.entrySet()) {
			SoQuai.Loai l = SoQuai.loai(e.getKey());
			if (l == null) {
				hong.add(e.getKey());
				continue;
			}
			JsonObject o = e.getValue(), c = o.getAsJsonObject("chi_so");
			if (l.mau() != c.get("mau").getAsDouble() || l.danh() != c.get("danh").getAsDouble() || l.toc() != c.get("toc").getAsDouble() || l.co() != c.get("co").getAsDouble()
				|| l.net().size() != o.getAsJsonArray("net").size() || !l.ten().equals(o.get("ten").getAsString())) saiSo.add(l.ma());
			net += l.net().size();
			if (!DefaultAttributes.hasSupplier(l.than())) {
				thieuMau.add(l.ma());
				continue;
			}
			AttributeSupplier s = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) l.than());
			if (!s.hasAttribute(Attributes.MAX_HEALTH) || !s.hasAttribute(Attributes.MOVEMENT_SPEED) || !s.hasAttribute(Attributes.SCALE)) thieuMau.add(l.ma());
			// loài có số đánh thì phải có đường gây sát thương: chỉ số của thân, hoặc đòn chạm của khung
			boolean hienLanh = Set.of("goat", "allay", "parrot", "axolotl", "frog", "bee", "horse", "cow", "squid", "turtle", "sniffer", "fox").contains(Json2.chu(o, "than", ""));
			if (l.danh() > 0 && !l.cham() && (hienLanh || !s.hasAttribute(Attributes.ATTACK_DAMAGE)) || l.danh() == 0 && l.cham()) thieuDanh.add(l.ma());
			if (l.mac().size() != (o.has("mac") ? o.getAsJsonObject("mac").size() : 0)) saiDo.add(l.ma());
			for (SoQuai.Do d : l.mac()) {
				mac++;
				ItemStack x = SoQuai.mon(d);
				var mau = x.get(DataComponents.DYED_COLOR);
				var so = x.get(DataComponents.ATTRIBUTE_MODIFIERS);
				if (so == null || !so.modifiers().isEmpty()) coGiap.add(l.ma() + "/" + d.o());
				if (x.isEmpty() || (d.rgb() >= 0 ? mau == null || mau.rgb() != d.rgb() : mau != null)) saiDo.add(l.ma() + "/" + d.o());
			}
		}
		Kiem.dung("có dữ liệu quái để thử", kho.size() >= 260, kho.size() + " loài, " + net + " nết, " + mac + " món mặc");
		Kiem.dung("mọi loài đọc được", hong.isEmpty(), hong);
		Kiem.dung("chỉ số, tên, số nết đúng như tệp", saiSo.isEmpty(), saiSo);
		Kiem.dung("thân nào cũng nhận được máu, tốc, cỡ", thieuMau.isEmpty(), thieuMau);
		Kiem.dung("loài có số đánh đều gây được đòn", thieuDanh.isEmpty(), thieuDanh);
		Kiem.dung("đồ mặc dựng được, đúng màu", saiDo.isEmpty(), saiDo);
		var giapGoc = new ItemStack(Items.DIAMOND_CHESTPLATE).get(DataComponents.ATTRIBUTE_MODIFIERS);
		Kiem.dung("đồ mặc chỉ để nhìn: không món nào cộng giáp, độ cứng hay chống hất lùi", coGiap.isEmpty() && giapGoc != null && !giapGoc.modifiers().isEmpty(), coGiap);
	}

	private static void docLoai() {
		SoQuai.Loai l = SoQuai.loai("q_sa_mac_nguoi_nam_cat");
		Kiem.dung("Kẻ Nằm Cát: máu 28, đánh 6, hệ gai, thân biết đánh nên không cần đòn chạm",
			l != null && l.mau() == 28 && l.danh() == 6 && l.he().ma().equals("gai") && l.than() == net.minecraft.world.entity.EntityTypes.ZOMBIE && !l.cham() && l.dich(), l);
		Kiem.dung("tham số nết lấy từ tệp, thiếu thì lấy mặc định của khuôn",
			l != null && l.net().get(0).p().so("nhip") == 180 && l.net().get(1).p().so("gay") == 0.7 && l.net().get(1).p().so("tam") == 12 && l.net().get(0).p().rgb == He.cua("gai").rgb(), "");
		Kiem.dung("đọc hai lần vẫn là một đối tượng", l == SoQuai.loai("q_sa_mac_nguoi_nam_cat"), "");
		Kiem.dung("mã lạ thì rỗng", SoQuai.loai("q_khong_co_loai_nay") == null, "");
		SoQuai.Loai phep = doc("horse", 7, true), hien = doc("allay", 0, true), ngua = doc("horse", 7, false);
		Kiem.dung("thân không có sát thương gốc thì dùng đòn chạm, kể cả khi tệp quên danh_phep", phep.cham() && ngua.cham(), "");
		Kiem.dung("ếch, dê, ong, cáo có chỉ số nhưng không tự đánh người: dùng đòn chạm; sói, gấu, người sắt tự đánh",
			doc("frog", 5, false).cham() && doc("goat", 6, false).cham() && doc("bee", 5, false).cham() && doc("fox", 5, false).cham() && !doc("wolf", 5, false).cham() && !doc("polar_bear", 6, false).cham() && !doc("iron_golem", 9, false).cham(), "");
		Kiem.dung("loài đánh 0 thì không bao giờ chạm đau", !hien.cham(), "");
		Kiem.nem("thân lạ bị từ chối", () -> doc("khong_phai_quai", 1, false));
		Kiem.nem("tham số nết lạ bị từ chối", () -> SoQuai.doc("q_x", JsonParser.parseString("{\"than\":\"zombie\",\"chi_so\":{},\"net\":[{\"ma\":\"don_tho\",\"so\":{\"la\":1}}]}").getAsJsonObject()));
	}

	private static SoQuai.Loai doc(String than, double danh, boolean phep) {
		return SoQuai.doc("q_x", JsonParser.parseString("{\"than\":\"" + than + "\",\"he\":\"tro\",\"chi_so\":{\"mau\":20,\"danh\":" + danh + ",\"danh_phep\":" + phep + ",\"toc\":1,\"co\":1},\"net\":[]}").getAsJsonObject());
	}

	private static void chiu() {
		Kiem.gan("không nết thì đòn giữ nguyên", SoQuai.chiu(List.of(), null), 1, 0);
		Kiem.gan("một nết thì lấy đúng số của nết", SoQuai.chiu(List.of(gan("a", 0.35, false)), null), 0.35, 1e-9);
		Kiem.gan("hai nết thì nhân nhau", SoQuai.chiu(List.of(gan("a", 0.5, false), gan("b", 1.4, false)), null), 0.7, 1e-9);
		Kiem.gan("giáp chồng giáp không xuống dưới 0,05", SoQuai.chiu(List.of(gan("a", 0.2, false), gan("b", 0.1, false)), null), 0.05, 1e-9);
		Kiem.gan("yếu chồng yếu không quá 2,2", SoQuai.chiu(List.of(gan("a", 1.8, false), gan("b", 2.2, false)), null), 2.2, 1e-9);
		Kiem.gan("số lạ của một nết bị bỏ qua", SoQuai.chiu(List.of(gan("a", Double.NaN, false), gan("b", -3, false), gan("c", 0.5, false)), null), 0.5, 1e-9);
		// số của nết phải tới được máu con quái: đi qua đúng bậc mà khung đăng ký trong LopDon
		for (double h : new double[] {0.05, 0.35, 1, 1.6, 2.2}) {
			LuatDon don = new LuatDon(true, 100, 40);
			don.nhan(DqQuai2.BAC, h);
			Kiem.gan("đòn 100 qua nết " + h, don.xong(), 100 * h, 1e-9);
		}
		List<SoQuai.Gan> hong = List.of(gan("hong_thu", 0, true), gan("b", 0.5, false));
		boolean dung = true;
		for (int i = 0; i < 8; i++) dung &= SoQuai.chiu(hong, null) == 0.5;
		Kiem.dung("nết ném lỗi coi như 1, nết còn lại vẫn tính", dung, "");
		int[] goi = {0};
		for (int i = 0; i < 8; i++) SoQuai.chay(hong.get(0), g -> goi[0]++);
		Kiem.dung("nết lỗi 5 lần bị ngắt", goi[0] == 0, goi[0]);
		SoQuai.quenHet();
		SoQuai.chay(hong.get(0), g -> goi[0]++);
		Kiem.dung("mở lại server thì nết được thử lại", goi[0] == 1, goi[0]);
	}

	private static void luot() {
		int[] moiTick = new int[DqQuai2.CHU_KY];
		boolean deu = true;
		for (int id = 0; id < 400; id++) {
			int lan = 0;
			for (int t = 0; t < 100; t++) {
				if (!DqQuai2.denLuot(id, t)) continue;
				lan++;
				if (t < DqQuai2.CHU_KY) moiTick[t]++;
			}
			deu &= lan == 10;
		}
		boolean rai = true;
		for (int n : moiTick) rai &= n == 40;
		Kiem.dung("mỗi con đúng một lượt mỗi 10 tick", deu, "");
		Kiem.dung("400 con thì mỗi tick chạy 40", rai, java.util.Arrays.toString(moiTick));
	}

	private static void nghiVaConPhu() throws Exception {
		Kiem.dung("đang ôm đồ thì chỉ còn nết cắp đồ chạy", !DqQuai2.netNghi("cap_do", true) && DqQuai2.netNghi("nhay_cao", true) && DqQuai2.netNghi("lao_toi", true) && DqQuai2.netNghi("keo_gan", true), "");
		Kiem.dung("không ôm đồ thì nết nào cũng chạy", !DqQuai2.netNghi("cap_do", false) && !DqQuai2.netNghi("nhay_cao", false), "");
		Kiem.gan("con nhỏ phân thân chạm đau 0,6 lần mẹ", DqQuai2.danhCham(5, true), 3, 1e-9);
		Mob con = rong(Skeleton.class), me = rong(Skeleton.class);
		dat(Entity.class, "tags", con, new java.util.HashSet<>(Set.of(NetPhanThan.CON, "dq2.quai.q_x")));
		dat(Entity.class, "tags", me, new java.util.HashSet<>(Set.of("dq2.quai.q_x")));
		Kiem.dung("vật ném, vũng, nổ xác của con nhỏ cũng chỉ 0,6 lần mẹ", Math.abs(DqQuai2.phanCon(con, 5) - 3) < 1e-9 && DqQuai2.phanCon(me, 5) == 5, DqQuai2.phanCon(con, 5));
		Kiem.gan("con thường chạm đúng số của loài", DqQuai2.danhCham(5, false), 5, 0);
		Kiem.dung("con gọi ra và con phân thân không tính vào số đã hạ", DqQuai2.conPhu(NetGoiBay.THE_CUA_CON) && DqQuai2.conPhu(List.of("dq2.quai.q_x", NetPhanThan.CON)), "");
		Kiem.dung("con mẹ, quái lồng, quái trong trận vẫn tính", !DqQuai2.conPhu(List.of("dq2.quai.q_x", NetPhanThan.DA_TACH, "quantri.spawner", "dq2raid")) && !DqQuai2.conPhu(List.of()), "");
		// mỗi cấp chậm trừ 15 %: từ cấp 7 (số 6) là đứng yên hẳn
		Kiem.dung("đứng rình là đứng yên nhưng không bị coi là đang ra chiêu", (NetDayLui.CAP_RINH + 1) * 0.15 >= 1 && !NetDayLui.capBan(NetDayLui.CAP_RINH) && NetDayLui.capBan(NetDayLui.CAP_KHUNG), NetDayLui.CAP_RINH + " / " + NetDayLui.CAP_KHUNG);
		Kiem.dung("người chơi làm choáng (số 6 và 9) thì quái không ra chiêu được, chậm thường thì vẫn ra", NetDayLui.capBan(6) && NetDayLui.capBan(9) && !NetDayLui.capBan(3) && !NetDayLui.capBan(0), "");
	}

	@SuppressWarnings("unchecked")
	private static <T> T rong(Class<T> lop) throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	/** Dựng thân thật (không qua hàm dựng vì không có thế giới), gắn việc nhắm người và việc đánh trả như game rồi xem khung bỏ gì. */
	private static List<String> conLai(Mob m, String loai) throws Exception {
		GoalSelector chon = new GoalSelector();
		chon.addGoal(1, rong(HurtByTargetGoal.class));
		chon.addGoal(2, rong(NearestAttackableTargetGoal.class));
		SoQuai.CHON_MUC.set(m, chon);
		SoQuai.giuHoa(m, SoQuai.loai(loai));
		return chon.getAvailableGoals().stream().map(g -> g.getGoal().getClass().getSimpleName()).sorted().toList();
	}

	private static void giuHoa() throws Exception {
		Kiem.dung("mở được bộ chọn mục tiêu của thân", SoQuai.CHON_MUC != null, SoQuai.CHON_MUC);
		List<String> traDon = List.of("HurtByTargetGoal"), du = List.of("HurtByTargetGoal", "NearestAttackableTargetGoal");
		Kiem.dung("xương khô trung lập chỉ còn đánh trả", conLai(rong(Skeleton.class), "q_bai_trieu_x_linh_mo_gio").equals(traDon), "");
		Kiem.dung("bọ bạc trung lập chỉ còn đánh trả", conLai(rong(Silverfish.class), "q_sa_mac_bo_hung_dong").equals(traDon), "");
		Kiem.dung("xương khô thù địch vẫn tự nhắm người", conLai(rong(Skeleton.class), "q_bien_sau_x_thoi_oc").equals(du), "");
		Kiem.dung("enderman trung lập giữ nguyên việc nổi giận của nó", conLai(rong(Enderman.class), "q_long_dat_x_nhat_quang").equals(du), "");
	}

	/** Việc còn lại của một thân sau khi khung xét: né người, hoảng chạy, cắn. */
	private static List<String> viecConLai(Mob m, String loai) throws Exception {
		GoalSelector viec = new GoalSelector();
		viec.addGoal(1, rong(FloatGoal.class));
		viec.addGoal(2, rong(PanicGoal.class));
		viec.addGoal(4, rong(AvoidEntityGoal.class));
		viec.addGoal(7, rong(MeleeAttackGoal.class));
		SoQuai.CHON_VIEC.set(m, viec);
		SoQuai.CHON_MUC.set(m, new GoalSelector());
		dat(LivingEntity.class, "brain", m, de().getBrain());
		SoQuai.giuHoa(m, SoQuai.loai(loai));
		return viec.getAvailableGoals().stream().map(g -> g.getGoal().getClass().getSimpleName()).sorted().toList();
	}

	private static void boNe() throws Exception {
		List<String> du = List.of("AvoidEntityGoal", "FloatGoal", "MeleeAttackGoal", "PanicGoal"), sai = new ArrayList<>();
		int so = 0;
		for (JsonObject o : Kho2.tatCa("quai").values()) {
			if (!Json2.chu(o, "than", "").equals("fox")) continue;
			so++;
			String ma = Json2.chu(o, "ma", "");
			if (!viecConLai(rong(Fox.class), ma).equals(Json2.chu(o, "loai", "").equals("hien") ? du : List.of("FloatGoal"))) sai.add(ma);
		}
		Kiem.dung("cáo có số đánh thôi né người, thôi hoảng, bỏ cú cắn gốc; cáo hiền giữ nguyên", so >= 9 && sai.isEmpty(), so + " loài cáo, sai " + sai);
		Kiem.dung("mèo rừng thù địch thôi né người nhưng vẫn tự cắn", viecConLai(rong(Ocelot.class), "q_nui_bang_x_meo_dom").equals(List.of("FloatGoal", "MeleeAttackGoal")), "");
		Kiem.dung("sói thù địch vẫn biết chạy khi cháy", viecConLai(rong(Wolf.class), "q_sa_mac_cho_hoang_do").equals(List.of("FloatGoal", "MeleeAttackGoal", "PanicGoal")), "");
		Kiem.dung("quái địch gốc giữ nguyên mọi việc", viecConLai(rong(Skeleton.class), "q_bien_sau_x_thoi_oc").equals(du), "");
	}

	/** Số việc hoảng chạy còn trong trí khôn thật của một thân sau khi khung xét; gốc thì đếm trước khi xét. */
	private static long hoang(Class<? extends Mob> lop, String loai, boolean goc) throws Exception {
		Mob m = rong(lop);
		dat(Entity.class, "random", m, RandomSource.create(1));
		Field nguon = lop.getDeclaredField("BRAIN_PROVIDER");
		nguon.setAccessible(true);
		@SuppressWarnings({"unchecked", "rawtypes"})
		Brain<?> b = ((Brain.Provider) nguon.get(null)).makeBrain(m, Brain.Packed.EMPTY);
		dat(LivingEntity.class, "brain", m, b);
		SoQuai.CHON_VIEC.set(m, new GoalSelector());
		if (!goc) SoQuai.giuHoa(m, SoQuai.loai(loai));
		long so = 0;
		for (Object bac : ((Map<?, ?>) SoQuai.VIEC_TRI.get(b)).values())
			for (Object viec : ((Map<?, ?>) bac).values()) so += ((Set<?>) viec).stream().filter(v -> v instanceof AnimalPanic<?>).count();
		return so;
	}

	private static void boHoang() throws Exception {
		Map<String, Class<? extends Mob>> than = Map.of("goat", Goat.class, "frog", Frog.class, "sniffer", Sniffer.class, "allay", Allay.class);
		List<String> sai = new ArrayList<>();
		int dich = 0;
		for (JsonObject o : Kho2.tatCa("quai").values()) {
			Class<? extends Mob> lop = than.get(Json2.chu(o, "than", ""));
			if (lop == null) continue;
			String ma = Json2.chu(o, "ma", "");
			boolean laDich = SoQuai.loai(ma).dich();
			if (laDich) dich++;
			if (hoang(lop, ma, true) != 1 || hoang(lop, ma, false) != (laDich ? 0 : 1)) sai.add(ma);
		}
		Kiem.dung("dê, ếch, thú đánh hơi, allay thù địch thôi hoảng chạy khi bị đánh; loài hiền và trung lập giữ nguyên", dich >= 8 && sai.isEmpty(), dich + " loài thù địch, sai " + sai);
	}

	@SuppressWarnings("unchecked")
	private static Brain<?> triHeo(Piglin heo) throws Exception {
		Field nguon = Piglin.class.getDeclaredField("BRAIN_PROVIDER");
		nguon.setAccessible(true);
		return ((Brain.Provider<Piglin>) nguon.get(null)).makeBrain(heo, Brain.Packed.EMPTY);
	}

	private static void nhamVaQuen() throws Exception {
		Piglin heo = rong(Piglin.class);
		dat(Entity.class, "random", heo, RandomSource.create(1));
		Brain<?> b = triHeo(heo);
		dat(LivingEntity.class, "brain", heo, b);
		LivingEntity nguoi = rong(Skeleton.class);
		dat(Entity.class, "uuid", nguoi, new java.util.UUID(1, 2));
		b.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new Vec3(1, 2, 3), 1, 0));
		SoQuai.quenDich(b);
		Kiem.dung("chưa nhắm ai thì chỗ đang đi được để yên", b.hasMemoryValue(MemoryModuleType.WALK_TARGET), "");
		SoQuai.nhoDich(b, nguoi, true);
		Kiem.dung("chỉ mục tiêu cho thân dùng trí nhớ thì ghi đúng ô nó đọc, kèm mối thù",
			b.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == nguoi && b.getMemory(MemoryModuleType.ANGRY_AT).orElse(null).equals(nguoi.getUUID()), "");
		b.setActiveActivityToFirstValid(List.of(Activity.FIGHT, Activity.AVOID, Activity.IDLE));
		boolean danh = b.isActive(Activity.FIGHT);
		SoQuai.quenDich(b);
		Kiem.dung("quên mục tiêu là quên cả người, mối thù và chỗ đang đuổi tới",
			!b.hasMemoryValue(MemoryModuleType.ATTACK_TARGET) && !b.hasMemoryValue(MemoryModuleType.ANGRY_AT) && !b.hasMemoryValue(MemoryModuleType.WALK_TARGET), "");
		b.setMemoryWithExpiry(MemoryModuleType.AVOID_TARGET, nguoi, 20);
		b.setActiveActivityToFirstValid(List.of(Activity.FIGHT, Activity.AVOID, Activity.IDLE));
		Kiem.dung("heo cắp xong chuyển từ đánh sang chạy trốn", danh && b.isActive(Activity.AVOID), "");
		Kiem.dung("thân nào đọc mục tiêu từ trí nhớ thì khung biết", SoQuai.danhTheoTri(heo) && SoQuai.danhTheoTri(rong(Breeze.class)) && !SoQuai.danhTheoTri(rong(Skeleton.class)) && !SoQuai.danhTheoTri(rong(Fox.class)), "");
		GoalSelector chon = new GoalSelector();
		int[] hoi = {0};
		chon.addGoal(1, new Goal() {
			{
				setFlags(java.util.EnumSet.of(Goal.Flag.TARGET));
			}

			@Override
			public boolean canUse() {
				hoi[0]++;
				return true;
			}
		});
		Mob xuong = rong(Skeleton.class);
		SoQuai.CHON_MUC.set(xuong, chon);
		boolean truoc = SoQuai.dangKhoa(xuong);
		SoQuai.khoaNham(xuong, true);
		boolean dang = SoQuai.dangKhoa(xuong);
		chon.tick();
		int khoa = hoi[0];
		SoQuai.khoaNham(xuong, false);
		Kiem.dung("khung biết con nào đang bị khoá mục tiêu để không chỉ người cho nó", !truoc && dang && !SoQuai.dangKhoa(xuong), truoc + ", " + dang);
		chon.tick();
		Kiem.dung("khoá thì thân không tự nhắm ai, mở ra thì nhắm lại", khoa == 0 && hoi[0] == 1, khoa + ", " + hoi[0]);
	}

	/** Thân nào không tự gây sự với người, hoặc có lúc bỏ qua người, thì khung phải chỉ mục tiêu. */
	private static void khungChi() throws Exception {
		Kiem.dung("khung nhắm trong 16 khối, người rón rén 12,8, tàng hình không giáp thì phải sát 2 khối", DqQuai2.nhinRa(256, 1) && !DqQuai2.nhinRa(257, 1) && DqQuai2.nhinRa(160, 0.8) && !DqQuai2.nhinRa(170, 0.8)
			&& DqQuai2.nhinRa(4, 0.07) && !DqQuai2.nhinRa(4.1, 0.07) && !DqQuai2.nhinRa(300, 5), "");
		Kiem.dung("khung chỉ mục tiêu cho nhện, xác đuối, heo, người gỗ, cáo, enderman",
			DqQuai2.khungChi(rong(Spider.class)) && DqQuai2.khungChi(rong(CaveSpider.class)) && DqQuai2.khungChi(rong(Drowned.class)) && DqQuai2.khungChi(rong(Piglin.class))
				&& DqQuai2.khungChi(rong(Creaking.class)) && DqQuai2.khungChi(rong(Fox.class)) && DqQuai2.khungChi(rong(Enderman.class)), "");
		Kiem.dung("xương khô, bọ bạc, heo vũ phu tự nhắm lấy", !DqQuai2.khungChi(rong(Skeleton.class)) && !DqQuai2.khungChi(rong(Silverfish.class)) && !DqQuai2.khungChi(rong(PiglinBrute.class)), "");
	}

	private static void dat(Class<?> lop, String ten, Object cua, Object gt) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		f.set(cua, gt);
	}

	/** Dê với trí khôn thật (đúng danh sách việc của game), vừa hết hạn nghỉ húc. */
	private static Goat de() throws Exception {
		Goat de = rong(Goat.class);
		dat(Entity.class, "random", de, RandomSource.create(1));
		Field nguon = Goat.class.getDeclaredField("BRAIN_PROVIDER");
		nguon.setAccessible(true);
		@SuppressWarnings("unchecked")
		Brain<Goat> b = ((Brain.Provider<Goat>) nguon.get(null)).makeBrain(de, Brain.Packed.EMPTY);
		dat(LivingEntity.class, "brain", de, b);
		SoQuai.CHON_VIEC.set(de, new GoalSelector());
		return de;
	}

	/** Sau khi khung xét, dê còn chuyển sang việc húc được không. */
	private static boolean conHuc(String loai) throws Exception {
		Goat de = de();
		Brain<Goat> b = de.getBrain();
		SoQuai.giuHoa(de, SoQuai.loai(loai));
		b.setActiveActivityToFirstValid(List.of(Activity.RAM, Activity.IDLE));
		return b.isActive(Activity.RAM);
	}

	private static void deTrungLap() throws Exception {
		List<String> sai = new ArrayList<>();
		int so = 0;
		for (JsonObject o : Kho2.tatCa("quai").values()) {
			if (!Json2.chu(o, "than", "").equals("goat")) continue;
			so++;
			String ma = Json2.chu(o, "ma", "");
			if (conHuc(ma) == Json2.chu(o, "loai", "").equals("trung_lap")) sai.add(ma);
		}
		Kiem.dung("dê trung lập không tự húc người, dê hiền và dê thù địch vẫn húc như thân gốc", so >= 7 && sai.isEmpty(), so + " loài dê, sai " + sai);
		Brain<Goat> b = de().getBrain();
		b.setMemory(MemoryModuleType.RAM_COOLDOWN_TICKS, 5000);
		SoQuai.khoaHuc(b);
		int con = b.getMemory(MemoryModuleType.RAM_COOLDOWN_TICKS).orElse(0);
		b.setMemory(MemoryModuleType.RAM_COOLDOWN_TICKS, 20);
		SoQuai.khoaHuc(b);
		int them = b.getMemory(MemoryModuleType.RAM_COOLDOWN_TICKS).orElse(0);
		Kiem.dung("hạn nghỉ còn dài thì để yên, sắp cạn thì đặt lại", con == 5000 && them > 5000, con + ", " + them);
	}

	private static void echAnMoi() {
		List<String> sai = new ArrayList<>();
		int hien = 0;
		for (JsonObject o : Kho2.tatCa("quai").values()) {
			if (!Json2.chu(o, "than", "").equals("frog")) continue;
			SoQuai.Loai l = SoQuai.loai(Json2.chu(o, "ma", ""));
			boolean giu = SoQuai.giuDanhThan(l.than(), l.danh());
			if (l.danh() <= 0) hien++;
			if (giu != l.danh() <= 0) sai.add(l.ma());
		}
		double goc = DefaultAttributes.getSupplier(EntityTypes.FROG).getBaseValue(Attributes.ATTACK_DAMAGE);
		Kiem.dung("ếch hiền giữ sức đánh của thân nên vẫn ăn được nham con một máu, ếch dữ lấy số của loài", hien >= 5 && sai.isEmpty() && goc >= 2, hien + " loài, gốc " + goc + ", sai " + sai);
		Kiem.dung("thân khác mà đánh 0 thì vẫn về 0", !SoQuai.giuDanhThan(EntityTypes.GOAT, 0) && !SoQuai.giuDanhThan(EntityTypes.FOX, 0), "");
		Kiem.dung("chiêu của ếch hiền không đau dù thân còn sức đánh", NetNhayCao.danhChieu(0, goc, false) == 0, "");
		Kiem.dung("loài có số đánh thì chiêu lấy số trên thân, thân không có thì lấy số của loài",
			NetNhayCao.danhChieu(5, 7.5, false) == 7.5 && NetNhayCao.danhChieu(5, null, false) == 5 && NetNhayCao.danhChieu(5, null, true) == 3, "");
	}

	private static void mucXo() {
		Kiem.dung("con có thẻ loài thì xô nhớ loài; cá thường và lính trong trận thì không",
			DqQuai2.nhoXo(Set.of("dq2.quai.q_x", "dq2.db.quay")) && !DqQuai2.nhoXo(Set.of()) && !DqQuai2.nhoXo(Set.of("dq2.net.nhay_cao")) && !DqQuai2.nhoXo(Set.of("dq2.quai.q_x", "dq2raid")), "");
		CompoundTag day = new CompoundTag();
		ListTag the = new ListTag(), so = new ListTag();
		for (String t : List.of("dq2.quai.q_bien_sau_sua_den", "dq2.net.manh_mua", "quantri.spawner", NetPhanThan.CON, NetCanhGiu.maThe(1, 2, 3))) the.add(StringTag.valueOf(t));
		CompoundTag mau = new CompoundTag();
		mau.putString("id", "minecraft:max_health");
		mau.putDouble("base", 15);
		so.add(mau);
		day.put("Tags", the);
		day.put("attributes", so);
		day.putString("CustomName", "x");
		day.putIntArray("UUID", new int[] {1, 2, 3, 4});
		CompoundTag giu = DqQuai2.phanXo(day);
		List<String> con = giu.getListOrEmpty("Tags").stream().map(t -> t.asString().orElse("")).toList();
		Kiem.dung("xô giữ thẻ loài, nết, thẻ lồng, thẻ con phụ; bỏ chỗ canh cũ", con.equals(List.of("dq2.quai.q_bien_sau_sua_den", "dq2.net.manh_mua", "quantri.spawner", NetPhanThan.CON)), con);
		Kiem.dung("xô giữ chỉ số, không giữ mã riêng của con vật", so.equals(giu.get("attributes")) && giu.keySet().equals(Set.of("Tags", "attributes")), giu.keySet());
		// xô nằm trong rương qua lần tắt mở server: phần nhớ loài phải ghi ra đĩa rồi đọc lại đúng như cũ
		var nho = TypedEntityData.<EntityType<?>>of(EntityTypes.AXOLOTL, giu);
		var ma = DataComponents.ENTITY_DATA.codecOrThrow();
		var lai = ma.parse(NbtOps.INSTANCE, ma.encodeStart(NbtOps.INSTANCE, nho).getOrThrow()).getOrThrow();
		Kiem.dung("phần nhớ loài trong xô ghi ra đĩa đọc lại không đổi, vẫn đúng thân", lai.equals(nho) && lai.type() == EntityTypes.AXOLOTL && lai.copyTagWithoutId().equals(giu), lai);
		Kiem.dung("con không có thẻ, chỉ số thì vẫn ra dữ liệu rỗng hợp lệ", DqQuai2.phanXo(new CompoundTag()).getListOrEmpty("Tags").isEmpty(), "");
	}

	/** Gói redstone-golem thả golem 240 hay 600 máu cạnh mọi ravager chưa có thẻ của nó: loài 2.0 gắn sẵn đúng thẻ mà mọi dòng tìm ravager trong gói đang loại ra. */
	private static void khongGolem() throws Exception {
		Path goi = Path.of(System.getProperty("dq2.res")).resolve("../../../datapacks/chinhmod/data/srg/function/tick_1s.mcfunction").normalize();
		List<String> tim = Files.readAllLines(goi).stream().filter(x -> !x.startsWith("#") && x.contains("type=ravager")).toList();
		Kiem.dung("mọi dòng tìm ravager trong gói golem đều bỏ qua con mang thẻ " + SoQuai.THE_KHONG_GOLEM, !tim.isEmpty() && tim.stream().allMatch(x -> x.contains("type=ravager,tag=!" + SoQuai.THE_KHONG_GOLEM + "]")), tim.size() + " dòng");
	}

	private static void linhTinh() {
		Kiem.dung("quái thường rơi nguyên liệu, quái lồng và quái trong trận thì không",
			DqQuai2.duocRoi(Set.of("dq2.quai.q_x")) && !DqQuai2.duocRoi(Set.of("dq2.quai.q_x", "quantri.spawner")) && !DqQuai2.duocRoi(Set.of("dq2.quai.q_x", "dq2raid")), "");
		Kiem.dung("số con trong lệnh bị ép về 1 tới 20", DqQuai2.soCon(null) == 1 && DqQuai2.soCon("0") == 1 && DqQuai2.soCon("7") == 7 && DqQuai2.soCon("9999") == 20 && DqQuai2.soCon("-5") == 1 && DqQuai2.soCon("abc") == 1, "");
		boolean ten = true;
		for (int d = 1; d <= 100; d++) ten &= Math.ceil(DqQuai2.gocTen(d) * 1.6) == d;
		Kiem.dung("tên bắn trúng ở tốc 1,6 đau đúng bằng số đánh của loài", ten && DqQuai2.gocTen(0) > 0, "");
		Kiem.dung("đuổi trong 32 khối cùng chiều, xa hơn hay sang chiều khác thì thôi", DqQuai2.conDuoi(true, 0) && DqQuai2.conDuoi(true, 32 * 32) && !DqQuai2.conDuoi(true, 32.1 * 32.1) && !DqQuai2.conDuoi(false, 0), "");
		List<String> sai = new ArrayList<>();
		for (JsonObject o : Kho2.tatCa("quai").values()) {
			String vk = SoQuai.vuKhiThan(Json2.chu(o, "than", ""));
			if (!vk.isEmpty() && !BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.Identifier.withDefaultNamespace(vk))) sai.add(vk);
		}
		Kiem.dung("món cầm tay theo thân đều có thật", sai.isEmpty() && SoQuai.vuKhiThan("skeleton").equals("bow"), sai);
	}
}
