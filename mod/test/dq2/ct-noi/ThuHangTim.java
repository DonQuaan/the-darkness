package dq2congtrinh;

import chung.Kiem;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

/** Hàng dò công trình ở luồng nền: mỗi lúc một lượt, mỗi người một lượt đang chờ, câu trả lời về đúng luồng gọi giao(). */
public class ThuHangTim {
	/** Nhiều luồng, như bể luồng của game: việc chạy từng lượt một phải do hàng giữ, không nhờ bể chỉ có một luồng. */
	private static final Executor NEN = r -> Thread.ofPlatform().daemon().start(r);
	private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3);

	public static void main(String[] a) throws Exception {
		motLuot();
		loi();
		boNguoi();
		tranHang();
		dong();
		gioiHan();
		Kiem.xong();
	}

	private static void doiMo(CountDownLatch mo) {
		try {
			mo.await();
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Gọi giao() như nhịp game tới khi đúng, tối đa 5 giây. */
	private static boolean doi(ChiMuc.HangTim<?> h, BooleanSupplier dung) throws InterruptedException {
		for (int i = 0; i < 1000 && !dung.getAsBoolean(); i++) {
			h.giao();
			TimeUnit.MILLISECONDS.sleep(5);
		}
		return dung.getAsBoolean();
	}

	private static void motLuot() throws Exception {
		var h = new ChiMuc.HangTim<String>(NEN);
		List<String> ra = new ArrayList<>();
		List<Long> luong = Collections.synchronizedList(new ArrayList<>());
		List<Thread> tra = new ArrayList<>();
		AtomicInteger dang = new AtomicInteger(), nhieu = new AtomicInteger();
		CountDownLatch mo = new CountDownLatch(1);
		for (UUID ai : List.of(A, B, C)) {
			boolean nhan = h.nhan(ai, bo -> {
				nhieu.accumulateAndGet(dang.incrementAndGet(), Math::max);
				luong.add(Thread.currentThread().threadId());
				doiMo(mo);
				dang.decrementAndGet();
				return "noi " + ai.getLeastSignificantBits();
			}, o -> {
				ra.add(o);
				tra.add(Thread.currentThread());
			});
			Kiem.dung("nhan luot cua nguoi " + ai.getLeastSignificantBits(), nhan && h.dangCho(ai), nhan);
		}
		boolean lai = h.nhan(A, bo -> "lan hai", ra::add);
		h.giao();
		Kiem.dung("bam don: dang cho thi khong nhan luot thu hai", !lai && ra.isEmpty(), lai + " " + ra);
		mo.countDown();
		boolean du = doi(h, () -> ra.size() == 3);
		Kiem.dung("tra loi du ba nguoi, dung thu tu", du && ra.equals(List.of("noi 1", "noi 2", "noi 3")), ra);
		Kiem.dung("moi luc mot luot", nhieu.get() == 1, nhieu.get());
		Kiem.dung("khong do o luong game", luong.size() == 3 && !luong.contains(Thread.currentThread().threadId()), luong);
		Kiem.dung("cau tra loi chay o luong goi giao()", tra.stream().allMatch(t -> t == Thread.currentThread()), tra);
		Kiem.dung("tra loi xong thi hoi tiep duoc", !h.dangCho(A) && h.nhan(A, bo -> "nua", ra::add) && doi(h, () -> ra.size() == 4), ra);
	}

	private static void loi() throws Exception {
		var h = new ChiMuc.HangTim<String>(NEN);
		List<String> ra = new ArrayList<>();
		h.nhan(A, bo -> {
			throw new StackOverflowError("thu");
		}, o -> ra.add("A " + o));
		h.nhan(B, bo -> "b", o -> {
			throw new IllegalStateException("thu, loi co y");
		});
		h.nhan(C, bo -> "c", o -> ra.add("C " + o));
		boolean du = doi(h, () -> ra.size() == 2);
		Kiem.dung("do bi loi thi van co cau tra loi rong; mot nguoi nhan hong khong lam mat phan nguoi sau", du && ra.equals(List.of("A null", "C c")) && !h.dangCho(B), ra);
	}

	private static void boNguoi() throws Exception {
		var h = new ChiMuc.HangTim<String>(NEN);
		List<String> ra = new ArrayList<>();
		CountDownLatch vao = new CountDownLatch(1), mo = new CountDownLatch(1);
		boolean[] biBo = {false};
		AtomicInteger chayB = new AtomicInteger();
		h.nhan(A, bo -> {
			vao.countDown();
			doiMo(mo);
			biBo[0] = bo.getAsBoolean();
			return "a cu";
		}, ra::add);
		h.nhan(B, bo -> "b" + chayB.incrementAndGet(), ra::add);
		vao.await();
		h.quen(A);
		h.quen(B);
		boolean moi = h.nhan(A, bo -> "a moi", ra::add); // thoát rồi vào lại hỏi tiếp trong lúc lượt cũ còn dở
		mo.countDown();
		boolean du = doi(h, () -> !ra.isEmpty());
		h.giao();
		Kiem.dung("nguoi da thoat: luot dang do biet minh bi bo, ket qua cu khong toi", du && moi && biBo[0] && ra.equals(List.of("a moi")), ra);
		Kiem.dung("nguoi da thoat khi con xep hang: khong do nua", chayB.get() == 0, chayB.get());
	}

	private static void tranHang() throws Exception {
		var h = new ChiMuc.HangTim<String>(NEN);
		CountDownLatch mo = new CountDownLatch(1);
		AtomicInteger ra = new AtomicInteger();
		int nhan = 0;
		for (int i = 0; i < 20; i++) if (h.nhan(new UUID(1, i), bo -> {
			doiMo(mo);
			return "x";
		}, o -> ra.incrementAndGet())) nhan++;
		mo.countDown();
		int n = nhan;
		Kiem.dung("hang co tran", nhan == ChiMuc.HangTim.TOI_DA && doi(h, () -> ra.get() == n), nhan);
		Kiem.dung("hang voi thi nhan tiep", h.nhan(A, bo -> "x", o -> {}), "");
	}

	private static void dong() throws Exception {
		var h = new ChiMuc.HangTim<String>(NEN);
		List<String> ra = new ArrayList<>();
		CountDownLatch vao = new CountDownLatch(1), mo = new CountDownLatch(1);
		AtomicInteger dang = new AtomicInteger(), nhieu = new AtomicInteger(), chayB = new AtomicInteger();
		h.nhan(A, bo -> {
			nhieu.accumulateAndGet(dang.incrementAndGet(), Math::max);
			vao.countDown();
			doiMo(mo);
			dang.decrementAndGet();
			return bo.getAsBoolean() ? "biet bi bo" : "muon";
		}, ra::add);
		h.nhan(B, bo -> "b" + chayB.incrementAndGet(), ra::add);
		vao.await();
		h.dong();
		boolean sach = !h.dangCho(A) && !h.dangCho(B);
		// mở server lại khi lượt cũ còn dở: lượt mới phải đợi nó xong
		boolean moi = h.nhan(A, bo -> {
			nhieu.accumulateAndGet(dang.incrementAndGet(), Math::max);
			dang.decrementAndGet();
			return "moi";
		}, ra::add);
		for (int i = 0; i < 20; i++) {
			h.giao();
			TimeUnit.MILLISECONDS.sleep(2);
		}
		boolean chuaChay = ra.isEmpty();
		mo.countDown();
		boolean du = doi(h, () -> !ra.isEmpty());
		h.giao();
		Kiem.dung("server dung: quen het nguoi cho, bo ket qua, luot con xep hang khong do nua", sach && chayB.get() == 0 && ra.equals(List.of("moi")), ra + " b " + chayB.get());
		Kiem.dung("mo lai thi do duoc, khong chay chong len luot cu", moi && chuaChay && du && nhieu.get() == 1, nhieu.get());
	}

	private static void gioiHan() {
		int cho = ChiMuc.HOI_TIM;
		Kiem.dung("moi nguoi 60 giay mot lan do", cho == 1200 && !ChiMuc.duocTim(100, 100 + cho - 1, 5) && ChiMuc.duocTim(100, 100 + cho, 5), cho);
		Kiem.dung("server nang thi khong do", ChiMuc.duocTim(null, 5, ChiMuc.MS_TRAN) && !ChiMuc.duocTim(null, 5, ChiMuc.MS_TRAN + 0.1), ChiMuc.MS_TRAN + " ms");
	}
}
