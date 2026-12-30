package dq2raid;

import chung.Kiem;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.Level;

/** Con quái vừa bị đưa về cửa phải quên đích cũ; dấu "đang bận"; bộ lọc lỗi của bài thử raid-2. */
public class ThuVeCua {
	private static final Vec3 TAM = new Vec3(0.5, 65, 0.5), CUA = new Vec3(0.5, 65, 42.5), NGOAI = new Vec3(-2.5, 68, 49.5);

	/** Thân nhện thật không dựng được ngoài game, chỉ cần biết đường nào được tính lại. */
	static final class NhenNav extends WallClimberNavigation {
		BlockPos toi;

		private NhenNav() {
			super(null, null);
		}

		@Override
		public Path createPath(BlockPos cho, int gan) {
			toi = cho;
			return null;
		}
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		truong();
		vex();
		vexCao();
		vexDich();
		mep();
		nhen();
		phantom();
		doi();
		ban();
		banCoHan();
		log();
		Kiem.xong();
	}

	private static <T> T rong(Class<T> lop) throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return lop.cast(((sun.misc.Unsafe) f.get(null)).allocateInstance(lop));
	}

	private static void dat(Class<?> lop, Object ai, String ten, Object giaTri) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		f.set(ai, giaTri);
	}

	/** Thân rỗng đứng ở cửa, có bộ lái và đường đi. */
	private static <T extends Mob> T than(Class<T> lop, PathNavigation nav) throws Exception {
		T m = rong(lop);
		dat(Mob.class, m, "moveControl", new MoveControl<>(m));
		dat(Mob.class, m, "navigation", nav);
		dat(Entity.class, m, "position", CUA);
		dat(Entity.class, m, "blockPosition", BlockPos.containing(CUA));
		return m;
	}

	private static void truong() {
		Kiem.dung("ba truong dich cua game con nguyen ten va kieu", SanRaid.DICH_PHANTOM != null && SanRaid.DICH_PHANTOM.getType() == Vec3.class
			&& SanRaid.NEO_PHANTOM != null && SanRaid.NEO_PHANTOM.getType() == BlockPos.class && SanRaid.DICH_DOI != null && SanRaid.DICH_DOI.getType() == BlockPos.class, "");
	}

	private static void vex() throws Exception {
		Vex m = than(Vex.class, rong(GroundPathNavigation.class));
		m.getMoveControl().setWantedPosition(NGOAI.x, NGOAI.y, NGOAI.z, 0.25);
		boolean truoc = m.getMoveControl().hasWanted();
		SanRaid.quenDich(m, CUA);
		Kiem.dung("vex ve cua thi thoi bay toi dich cu", truoc && !m.getMoveControl().hasWanted(), truoc);

		// o moi huong va xa toi dau, cho vex luon ngau nhien (7 o quanh tam cua no) van nam trong san
		int ngoai = 0;
		for (int do_ = 0; do_ < 360; do_++) {
			double g = Math.toRadians(do_);
			dat(Entity.class, m, "position", new Vec3(TAM.x + 60 * Math.cos(g), 70, TAM.z + 60 * Math.sin(g)));
			SanRaid.keoTam(m, TAM);
			BlockPos o = m.getBoundOrigin();
			for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) if (!SanRaid.trongSan(o.getX() + dx + 0.5, o.getZ() + dz + 0.5, TAM, 0)) ngoai++;
		}
		Kiem.dung("cho vex chon dich ngau nhien khong tho ra ngoai san", ngoai == 0, ngoai);
		dat(Entity.class, m, "position", new Vec3(10.5, 66, -8.5));
		SanRaid.keoTam(m, TAM);
		Kiem.dung("vex o sau trong san thi van lay quanh cho no dung", m.getBoundOrigin().equals(new BlockPos(10, 66, -9)), m.getBoundOrigin());
	}

	/** Vex xuyên sàn: chỗ thấp nhất nó tự chọn vẫn phải cao hơn mức bị coi là rơi, dù nó đang ở đâu. */
	private static void vexCao() throws Exception {
		Vex m = than(Vex.class, rong(GroundPathNavigation.class));
		boolean duoi = false;
		for (double y : new double[] {TAM.y - 30, TAM.y - 5.9, TAM.y - 1, TAM.y, TAM.y + 4, TAM.y + 25}) {
			dat(Entity.class, m, "position", new Vec3(10.5, y, 10.5));
			SanRaid.keoTam(m, TAM);
			int o = m.getBoundOrigin().getY();
			duoi |= SanRaid.duoiSan(o - 5 + 0.5, TAM) || o > TAM.y + SanRaid.CAO_VEX;
		}
		Kiem.dung("vex khong tu chon cho duoi san hay troi mai len cao", !duoi, "");
		dat(Entity.class, m, "position", new Vec3(10.5, TAM.y + 4, 10.5));
		SanRaid.keoTam(m, TAM);
		Kiem.dung("vex o tang tren thi tam luon van o tang tren", m.getBoundOrigin().getY() == (int) TAM.y + 4, m.getBoundOrigin());
	}

	/** Đích một nết đặt ra ngoài sân hay xuống gầm: con vex không được bay theo, và cú lao đang dở không bị đứt. */
	private static void vexDich() throws Exception {
		Predicate<BlockPos> san = o -> o.getY() == 64; // mặt sàn một lớp, dưới gầm là khoảng không
		Predicate<BlockPos> hao = o -> o.getY() == 61; // lòng hào sâu ba khối
		Vec3 trong = new Vec3(10.5, 66, 10.5), sauTuong = new Vec3(-4.5, 66, -46.5), gam = new Vec3(-3.5, 62, -20.5);
		Kiem.dung("dich trong san, sau tuong, duoi gam, long hao", SanRaid.dichTrongSan(trong, TAM, san) && !SanRaid.dichTrongSan(sauTuong, TAM, san) && !SanRaid.dichTrongSan(gam, TAM, san)
			&& SanRaid.dichTrongSan(gam, TAM, hao), "");
		Vex m = than(Vex.class, rong(GroundPathNavigation.class));
		dat(Entity.class, m, "uuid", UUID.randomUUID());
		Map<UUID, SanRaid.Dich> nho = new HashMap<>();
		m.getMoveControl().setWantedPosition(sauTuong.x, sauTuong.y, sauTuong.z, 1.25);
		SanRaid.giuDich(m, TAM, san, nho);
		Kiem.dung("chua co dich nao trong san thi thoi bay", !m.getMoveControl().hasWanted() && nho.isEmpty(), nho);
		m.getMoveControl().setWantedPosition(trong.x, trong.y, trong.z, 1);
		SanRaid.giuDich(m, TAM, san, nho);
		Kiem.dung("dich trong san thi de nguyen", wanted(m).equals(trong), wanted(m));
		for (Vec3 xau : new Vec3[] {sauTuong, gam}) {
			m.getMoveControl().setWantedPosition(xau.x, xau.y, xau.z, 1.25);
			SanRaid.giuDich(m, TAM, san, nho);
			Kiem.dung("dich xau thi bay tiep toi dich cu, dung toc cu", wanted(m).equals(trong) && m.getMoveControl().getSpeedModifier() == 1, wanted(m) + " toc " + m.getMoveControl().getSpeedModifier());
			Kiem.dung("con vex ay van duoc noi mep", SanRaid.noi(m, TAM) == SanRaid.XA, SanRaid.noi(m, TAM));
		}
		m.getMoveControl().setWait();
		SanRaid.giuDich(m, TAM, san, nho);
		Kiem.dung("bay toi noi roi thi quen dich cu", nho.isEmpty(), nho);
	}

	private static Vec3 wanted(Mob m) {
		return new Vec3(m.getMoveControl().getWantedX(), m.getMoveControl().getWantedY(), m.getMoveControl().getWantedZ());
	}

	private static void mep() throws Exception {
		Mob vex = than(Vex.class, rong(GroundPathNavigation.class)), doi = rong(Bat.class), nhen = rong(Spider.class);
		vex.getMoveControl().setWantedPosition(30.5, 66, 30.5, 1);
		int noi = SanRaid.noi(vex, TAM);
		Kiem.dung("vex lao vao nguoi sat tuong, qua da 6 o thi de no tu vong lai, xa hon thi dua ve", SanRaid.trongSan(33.5, 33.5, TAM, noi) && SanRaid.trongSan(50.5, 10.5, TAM, noi)
			&& !SanRaid.trongSan(51.5, 10.5, TAM, noi), noi);
		vex.getMoveControl().setWait();
		Kiem.dung("vex khong co dich thi cung duoc noi", SanRaid.noi(vex, TAM) == noi, "");
		vex.getMoveControl().setWantedPosition(NGOAI.x, NGOAI.y, NGOAI.z, 1);
		Kiem.dung("vex dang bay toi dich ngoai san thi khong duoc noi", SanRaid.noi(vex, TAM) == 1, SanRaid.noi(vex, TAM));
		Kiem.dung("doi ap vao song sat o lung cua chua phai la ra ngoai", SanRaid.trongSan(0.5, -46.6, TAM, SanRaid.noi(doi, TAM)) && !SanRaid.trongSan(0.5, -47.6, TAM, SanRaid.noi(doi, TAM)), "");
		Kiem.dung("con khac ra qua tuong la bi dua ve", !SanRaid.trongSan(46.5, 10.5, TAM, SanRaid.noi(nhen, TAM)) && !SanRaid.trongSan(33.5, 32.5, TAM, SanRaid.noi(nhen, TAM)), "");
	}

	private static void nhen() throws Exception {
		NhenNav nav = rong(NhenNav.class);
		Spider m = than(Spider.class, nav);
		SanRaid.quenDich(m, CUA);
		Kiem.dung("nhen ve cua thi dich leo duoc thay bang cho dang dung", BlockPos.containing(CUA).equals(nav.toi), nav.toi);
	}

	private static void phantom() throws Exception {
		Phantom m = than(Phantom.class, rong(GroundPathNavigation.class));
		SanRaid.DICH_PHANTOM.set(m, NGOAI);
		SanRaid.quenDich(m, CUA);
		Kiem.dung("phantom ve cua thi diem lai doi ve cua", CUA.equals(SanRaid.DICH_PHANTOM.get(m)), SanRaid.DICH_PHANTOM.get(m));

		// vong luon: ban kinh toi 15 quanh goc nho cua o tam vong
		int ngoai = 0;
		for (int do_ = 0; do_ < 360; do_++) {
			double g = Math.toRadians(do_);
			SanRaid.NEO_PHANTOM.set(m, BlockPos.containing(TAM.x + 60 * Math.cos(g), 90, TAM.z + 60 * Math.sin(g)));
			SanRaid.keoTam(m, TAM);
			BlockPos o = (BlockPos) SanRaid.NEO_PHANTOM.get(m);
			for (int v = 0; v < 360; v += 3) {
				double r = Math.toRadians(v);
				if (!SanRaid.trongSan(o.getX() + 15 * Math.cos(r), o.getZ() + 15 * Math.sin(r), TAM, 0)) ngoai++;
			}
		}
		Kiem.dung("vong luon quanh tam da keo vao khong ra ngoai san", ngoai == 0, ngoai);
		BlockPos gan = new BlockPos(12, 90, -7);
		SanRaid.NEO_PHANTOM.set(m, gan);
		SanRaid.keoTam(m, TAM);
		Kiem.dung("tam vong da o trong thi giu nguyen", gan.equals(SanRaid.NEO_PHANTOM.get(m)), SanRaid.NEO_PHANTOM.get(m));
		SanRaid.NEO_PHANTOM.set(m, null);
		SanRaid.keoTam(m, TAM);
		Kiem.dung("phantom chua co tam vong thi khong dung toi", SanRaid.NEO_PHANTOM.get(m) == null, "");
	}

	private static void doi() throws Exception {
		Bat m = than(Bat.class, rong(GroundPathNavigation.class));
		SanRaid.DICH_DOI.set(m, BlockPos.containing(NGOAI));
		SanRaid.quenDich(m, CUA);
		Kiem.dung("doi ve cua thi quen diem ngau nhien cu", SanRaid.DICH_DOI.get(m) == null, SanRaid.DICH_DOI.get(m));
	}

	private static void ban() {
		Kiem.dung("con dang bi keo di loi hay xe thi la dang ban", SanRaid.dangKeo(Set.of("dq2raid", KeoQuai.THE + "cd")), "");
		Kiem.dung("con chi mang the raid thi khong", !SanRaid.dangKeo(Set.of("dq2raid", "dq2.quai.q_x")) && !SanRaid.dangKeo(Set.of()), "");
	}

	/** Nhịp giữ sân thật với một con đứng yên một chỗ: tick nó bị coi là kẹt, -1 nếu 2,5 phút vẫn không. */
	private static int ketLuc(Set<String> the, Vec3 cho, Vec3 dich) {
		SanRaid.Neo n = new SanRaid.Neo(cho, 0);
		for (int nay = 0; nay <= 3000; nay += 10) {
			if (SanRaid.dangBan(false, the, cho, dich, n.khongTien(cho, nay))) n.ban(nay);
			if (n.ket(cho, nay)) return nay;
		}
		return -1;
	}

	private static void banCoHan() {
		Set<String> keo = Set.of("dq2raid", KeoQuai.THE + "cd"), thuong = Set.of("dq2raid");
		Vec3 giua = new Vec3(0.5, 65, 20.5);
		Kiem.dung("con bi keo ma vuong giua duong bi dua ve sau chung 25 giay", ketLuc(keo, giua, TAM) == 490 && ketLuc(keo, giua, null) == 490, ketLuc(keo, giua, TAM) + " tick");
		Kiem.dung("con thuong dung yen van ket sau 20 giay", ketLuc(thuong, giua, TAM) == SanRaid.HAN_KET, ketLuc(thuong, giua, TAM));
		Vec3 satDich = TAM.add(SanRaid.TAM_VIEC, 0, 0), ngoai = TAM.add(SanRaid.TAM_VIEC + 0.5, 0, 0);
		Kiem.dung("con da toi quanh dich thi gam loi bao lau cung khong bi dua ve", ketLuc(keo, satDich, TAM) == -1 && ketLuc(keo, ngoai, TAM) == 490, ketLuc(keo, ngoai, TAM));
		Kiem.dung("dang vung tay thi ban du het tien; con khong bi keo thi dich khong cuu duoc", SanRaid.dangBan(true, thuong, giua, null, 100000) && !SanRaid.dangBan(false, thuong, TAM, TAM, 0), "");

		SanRaid.Neo n = new SanRaid.Neo(giua, 0);
		int duoiMot = n.khongTien(giua.add(0.9, 0, 0), 100), nhay = n.khongTien(giua.add(0, 1.3, 0), 200), mot = n.khongTien(giua.add(1, 0, 0), 300);
		Kiem.dung("nhich duoi mot khoi hay nhay tai cho khong phai tien, du mot khoi ngang moi tinh", duoiMot == 100 && nhay == 200 && mot == 0, duoiMot + " " + nhay + " " + mot);
		Kiem.dung("moc tien moi la cho vua toi", n.khongTien(giua.add(1, 0, 0), 350) == 50, "");
		n.dat(giua, 1000);
		Kiem.dung("dua ve cua hay dat lai neo thi dem tien tu dau", n.khongTien(giua, 1010) == 10, n.khongTien(giua, 1010));

		// đi chậm quanh quẩn dưới 2 khối quanh neo (bị chen ở dốc) vẫn là đang tiến, nên vẫn được coi là bận
		SanRaid.Neo c = new SanRaid.Neo(giua, 0);
		boolean yen = true;
		for (int nay = 10; nay <= 3000; nay += 10) {
			Vec3 o = giua.add(nay / 300 % 2 * 1.2, 0, 0);
			if (SanRaid.dangBan(false, keo, o, TAM, c.khongTien(o, nay))) c.ban(nay);
			yen &= !c.ket(o, nay);
		}
		Kiem.dung("con nhich tung khoi moi 15 giay khong bi dua ve", yen, "");
	}

	private static void log() {
		RuntimeException that = new IllegalStateException("hong that"), coY = new IllegalStateException("co y");
		Kiem.dung("loi cua moi bo ghi dq deu tinh", Thu2B.laLoi("dq2", Level.ERROR, "[2.0] loi", that) && Thu2B.laLoi("dqboss", Level.ERROR, "x", null)
			&& Thu2B.laLoi("dqchung", Level.ERROR, "[SuKien] ham nghe loi", that) && Thu2B.laLoi("dqraid", Level.FATAL, "x", null), "");
		Kiem.dung("ngoai le co y thi bo qua", !Thu2B.laLoi("dqchung", Level.ERROR, "[SuKien] ham nghe loi", coY), "");
		Kiem.dung("mod khac, canh bao va dong cua bai thu khong tinh", !Thu2B.laLoi("lootr", Level.ERROR, "x", null) && !Thu2B.laLoi(null, Level.ERROR, "x", null)
			&& !Thu2B.laLoi("dq2", Level.WARN, "x", null) && !Thu2B.laLoi("dq2", Level.ERROR, "[Thu] HONG 1: x", null), "");
	}
}
