package dq2quai;

import chung.Kiem;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.phys.Vec3;

/** Con đang bị bên khác khoá thì thân tự lái không bị ghim, nết cắp đồ không cắp, kẻ đang ôm đồ thôi chạy khi trận kéo nó. */
public class ThuNet1Khoa {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		khoaCuaTran();
		ghim();
		capDo();
		theKeo();
		quenNguoi();
		Kiem.xong();
	}

	@SuppressWarnings("unchecked")
	private static <T> T rong(Class<T> lop) throws Exception {
		var f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	/** Thân rỗng chỉ có bộ chọn mục tiêu: đủ để khoá và hỏi khoá, đụng tới thứ khác là lỗi. */
	private static <T extends Mob> T than(Class<T> lop, boolean khoa) throws Exception {
		T m = rong(lop);
		SoQuai.CHON_MUC.set(m, new GoalSelector());
		if (khoa) SoQuai.khoaNham(m, true);
		return m;
	}

	private static void khoaCuaTran() throws Exception {
		Mob m = than(Vex.class, false);
		Kiem.dung("chưa ai khoá thì không coi là khoá", !SoQuai.dangKhoa(m), "");
		Method khoa = Class.forName("dq2raid.KeoQuai").getDeclaredMethod("khoa", Mob.class, boolean.class);
		khoa.setAccessible(true);
		khoa.invoke(null, m, true);
		Kiem.dung("khoá của trận (KeoQuai) thì nết nhìn thấy", SoQuai.dangKhoa(m), "");
		khoa.invoke(null, m, false);
		Kiem.dung("trận thả thì hết khoá", !SoQuai.dangKhoa(m), "");
	}

	@SuppressWarnings("unchecked")
	private static List<Object> hen() throws Exception {
		Field f = Class.forName("dq2nen.Nhip2").getDeclaredField("HEN");
		f.setAccessible(true);
		return (List<Object>) f.get(null);
	}

	private static void ghim() throws Exception {
		List<Object> hen = hen();
		hen.clear();
		Vex khoa = than(Vex.class, true);
		NetDayLui.ghim(khoa, 20);
		Kiem.dung("thân tự lái đang bị khoá thì không ghim", hen.isEmpty() && !khoa.needsSync, hen.size());

		Vex m = than(Vex.class, false);
		NetDayLui.ghim(m, 20);
		Kiem.dung("không khoá thì ghim như cũ", hen.size() == 1 && m.needsSync, hen.size());
		SoQuai.khoaNham(m, true);
		Object viec = hen.removeFirst();
		Method lay = viec.getClass().getDeclaredMethod("viec");
		lay.setAccessible(true);
		((Runnable) lay.invoke(viec)).run();
		Kiem.dung("bị khoá giữa chừng thì buông, không hẹn lượt sau", hen.isEmpty(), hen.size());
	}

	private static void capDo() throws Exception {
		ServerPlayer p = rong(ServerPlayer.class);
		for (boolean khoa : new boolean[] {true, false}) {
			Net.Con c = new Net.Con(than(Vex.class, khoa), "x", null, null);
			c.nho[2] = 100; // đang trong lúc rình
			if (khoa) {
				new NetCapDo().danhTrung(c, p, 4);
				Kiem.dung("bị khoá thì đòn trúng cũng không cắp", c.nho[0] == 0 && NetCapDo.DANG.isEmpty(), c.nho[0]);
			} else {
				// ngoài game thì chỗ đụng tới túi đồ ném Error chứ không phải Exception
				Throwable loi = null;
				try {
					new NetCapDo().danhTrung(c, p, 4);
				} catch (RuntimeException | LinkageError x) {
					loi = x;
				}
				Kiem.dung("đối chứng: không khoá thì đi tiếp tới chỗ đụng thế giới", loi != null, loi == null ? "không lỗi" : loi.getClass().getSimpleName());
			}
		}
	}

	private static void theKeo() throws Exception {
		Field f = Class.forName("dq2raid.KeoQuai").getDeclaredField("THE");
		f.setAccessible(true);
		String the = (String) f.get(null);
		Kiem.dung("thẻ trận đang kéo thì kẻ cắp thôi chạy", NetCapDo.tranDangKeo(List.of("dq2raid", the + "chien_dich")), the);
		Kiem.dung("con trong trận mà không bị kéo thì vẫn chạy", !NetCapDo.tranDangKeo(List.of("dq2raid", "dq2.con", new UUID(1, 2).toString())), "");
	}

	private static void dat(Class<?> lop, String ten, Object doi, Object gia) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		f.set(doi, gia);
	}

	/** Trí khôn thật của gió xoáy: loài cắp đồ duy nhất ngoài heo nhắm người bằng trí nhớ. */
	@SuppressWarnings("unchecked")
	private static void quenNguoi() throws Exception {
		Field nguon = Breeze.class.getDeclaredField("BRAIN_PROVIDER");
		nguon.setAccessible(true);
		for (boolean keo : new boolean[] {true, false}) {
			Breeze m = rong(Breeze.class);
			dat(Entity.class, "random", m, RandomSource.create(1));
			dat(Entity.class, "tags", m, new HashSet<>(keo ? Set.of("dq2raid", "dq2raid.keo.chien_dich") : Set.of("dq2raid")));
			Brain<?> b = ((Brain.Provider<Breeze>) nguon.get(null)).makeBrain(m, Brain.Packed.EMPTY);
			dat(LivingEntity.class, "brain", m, b);
			b.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new Vec3(1, 2, 3), 1, 0));
			b.setMemory(MemoryModuleType.ATTACK_TARGET, rong(Skeleton.class));
			NetCapDo.quenNguoi(m);
			boolean quen = !b.hasMemoryValue(MemoryModuleType.ATTACK_TARGET), conDuong = b.hasMemoryValue(MemoryModuleType.WALK_TARGET);
			Kiem.dung(keo ? "ôm đồ mà trận kéo: quên người, giữ chỗ trận chỉ" : "ôm đồ tự chạy: quên cả người lẫn chỗ đang đuổi tới", quen && conDuong == keo, quen + " " + conDuong);
		}
	}
}
