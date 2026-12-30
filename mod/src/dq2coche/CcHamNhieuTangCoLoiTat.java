package dq2coche;

import dq2coche.CcPhongBayVaCoQuan.CongTrinhDang;
import com.google.gson.JsonObject;
import dq2nen.*;
import dqchung.*;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;

/** Hầm lối tắt: đi hết nhiều nhánh trong công trình thì mở được chốt; từ cửa hầm, hoặc vừa chết xong, bấm trong Sổ để quay lại chốt. */
public final class CcHamNhieuTangCoLoiTat implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		int it = k.nguyen("it", 6), nhieu = k.nguyen("nhieu", 24), giu = k.nguyen("giu", 8), tran = k.nguyen("tran", 6);
		int xa = k.nguyen("xa", 12), cuaSo = k.nguyen("cua_so", 12000), cach = k.nguyen("cach", 200);
		k.moiNguoi(20, p -> {
			var c = CongTrinhDang.noi(p, p.blockPosition());
			if (c == null) return;
			BlockPos o = p.blockPosition();
			ChotHam.Di d = k.<Map<String, ChotHam.Di>>nho(p, "di", HashMap::new).computeIfAbsent(c.khoa(), x -> new ChotHam.Di());
			if (d.cua == null) d.cua = o;
			d.o.add(ChotHam.oLuoi(o.getX(), o.getY(), o.getZ()));
			var h = c.hop();
			if (d.o.size() < d.moc + ChotHam.can((long) h.getXSpan() * h.getYSpan() * h.getZSpan(), it, nhieu)) return;
			if (p.level().canSeeSky(o) || !p.onGround() || Nhip2.tuGiaoChien(p) < cach) return;
			JsonObject so = cuaToi(k, p), cu = so.has(c.khoa()) ? so.getAsJsonObject(c.khoa()) : null;
			BlockPos cua = cu == null ? d.cua : BlockPos.of(cu.get("cua").getAsLong());
			if (o.distSqr(cua) <= (long) xa * xa) return;
			d.moc = d.o.size();
			JsonObject moi = new JsonObject();
			moi.addProperty("cho", o.asLong());
			moi.addProperty("cua", cua.asLong());
			moi.addProperty("chieu", p.level().dimension().identifier().toString());
			so.remove(c.khoa()); // ghi lại để chốt mới đứng cuối, chốt cũ nhất bị bỏ trước
			so.add(c.khoa(), moi);
			while (so.size() > giu) so.remove(so.keySet().iterator().next());
			k.soTheGioi().add(p.getUUID().toString(), so);
			k.ghi();
			Chu.chat(p, "Đã mở chốt lối tắt ở độ cao " + o.getY() + ". Quay lại cửa hầm, mở Sổ Thắp Đêm để đi tắt tới đây.", ChatFormatting.GREEN);
		});
		k.chet(p -> {
			var c = CongTrinhDang.noi(p, p.blockPosition());
			k.quen(p, "chet");
			if (c != null && cuaToi(k, p).has(c.khoa())) k.nho(p, "chet", () -> new ChotHam.Chet(c.khoa(), Nhip2.tick()));
		});
		k.hoiSinh(p -> {
			JsonObject x = cuaToi(k, p).getAsJsonObject(gucO(k, p).khoa());
			if (x != null && p.level().dimension().identifier().toString().equals(x.get("chieu").getAsString()))
				Chu.chat(p, "Vừa bỏ mạng trong hầm: trang " + k.ten() + " trong Sổ Thắp Đêm đưa bạn về chốt.", ChatFormatting.AQUA);
		});
		k.trang("minecraft:iron_door", (p, man) -> {
			man.them(Khoi.dong("Đi hết nhiều nhánh của một công trình ngầm thì chốt tự mở. Đứng ở cửa hầm, hoặc vừa chết xong, bấm để quay lại chốt."));
			int i = 0;
			for (var e : cuaToi(k, p).entrySet()) {
				var x = e.getValue().getAsJsonObject();
				BlockPos cho = BlockPos.of(x.get("cho").getAsLong()), cua = BlockPos.of(x.get("cua").getAsLong());
				man.them(Khoi.muc("Chốt ở " + cho.toShortString() + ", cửa hầm " + cua.toShortString()).nut("di:" + i++, "Đi tắt"));
			}
			if (i == 0) man.them(Khoi.dong("Chưa mở chốt nào.").mau("gray"));
		}, (p, nut) -> {
			var ds = new ArrayList<>(cuaToi(k, p).entrySet());
			int i = java.util.stream.IntStream.range(0, ds.size()).filter(n -> nut.equals("di:" + n)).findFirst().orElse(ds.size());
			if (i == ds.size()) return;
			var x = ds.get(i).getValue().getAsJsonObject();
			BlockPos cho = BlockPos.of(x.get("cho").getAsLong()), cua = BlockPos.of(x.get("cua").getAsLong()); // chốt và cửa hầm
			ChotHam.Chet chet = gucO(k, p);
			ServerLevel w = p.level(); boolean cungChieu = w.dimension().identifier().toString().equals(x.get("chieu").getAsString());
			if (Guc.dangGuc(p) || !ChotHam.duoc(cungChieu, Math.sqrt(p.blockPosition().distSqr(cua)), xa, chet.khoa().equals(ds.get(i).getKey()) ? Nhip2.tick() - chet.luc() : -1, cuaSo, Nhip2.tuGiaoChien(p), cach)) {
				Chu.chat(p, "Chưa đi tắt được: đứng ở cửa hầm (hoặc vừa chết xong), cùng chiều và ngoài giao chiến.", ChatFormatting.YELLOW);
				return;
			}
			if (!w.getBlockState(cho).getCollisionShape(w, cho).isEmpty() || !w.getBlockState(cho.above()).getCollisionShape(w, cho.above()).isEmpty()
				|| w.getBlockState(cho.below()).getCollisionShape(w, cho.below()).isEmpty() || !w.getFluidState(cho).isEmpty() || !w.getFluidState(cho.above()).isEmpty()
				|| w.getBlockState(cho).getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock) {
				Chu.chat(p, "Chốt đã bị lấp hoặc không còn chỗ đứng. Đi bộ xuống để mở chốt mới.", ChatFormatting.RED);
				return;
			}
			if (k.tranGio(p, "di", 1, tran) == 0) {
				Chu.chat(p, "Giờ này đã đi tắt đủ " + tran + " lần.", ChatFormatting.YELLOW);
				return;
			}
			k.quen(p, "chet");
			p.stopRiding(); // còn ngồi trên thú hay xe thì bị kéo ngược lại
			p.teleportTo(cho.getX() + 0.5, cho.getY(), cho.getZ() + 0.5);
			p.resetFallDistance(); // đang rơi mà đi tắt thì không mang theo cú ngã
		});
	}

	/** Các chốt của người này; chưa có thì bảng rỗng, chỉ ghi sổ khi mở chốt. */
	private static JsonObject cuaToi(KhungCoChe k, ServerPlayer p) {
		JsonObject so = k.soTheGioi(), cua = so.getAsJsonObject(p.getUUID().toString());
		return cua != null ? cua : new JsonObject();
	}

	private static ChotHam.Chet gucO(KhungCoChe k, ServerPlayer p) { return k.nho(p, "chet", () -> new ChotHam.Chet("", 0)); }

	/** Trí nhớ về một lượt đi hầm và phần tính thuần của lối tắt. */
	static final class ChotHam {
		static final class Di {
			final Set<Long> o = new HashSet<>();
			BlockPos cua;
			int moc;
		}

		/** Công trình vừa gục trong đó và lúc gục (tick). */
		record Chet(String khoa, int luc) {}

		/** Ô lưới 8 khối đã đi qua, gói ba toạ độ vào một số. */
		static long oLuoi(int x, int y, int z) { return BlockPos.asLong(x >> 3, y >> 3, z >> 3); }

		/** Số ô mới phải đi qua để mở chốt: một phần sáu thể tích công trình, ép trong [it, nhieu]. */
		static int can(long theTich, int it, int nhieu) { return (int) Math.max(it, Math.min(nhieu, theTich / (512 * 6))); }

		/** Được đi tắt khi cùng chiều, ngoài giao chiến, và đang ở cửa hầm hoặc vừa chết (tuChet < 0 là chưa chết). */
		static boolean duoc(boolean cungChieu, double xaCua, double xa, int tuChet, int cuaSo, int tuDanh, int cach) {
			return cungChieu && tuDanh >= cach && (xaCua <= xa || tuChet >= 0 && tuChet <= cuaSo);
		}
	}
}
