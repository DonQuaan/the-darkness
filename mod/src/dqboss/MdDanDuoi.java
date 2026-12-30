package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Đạn đuổi: các khối hiện quanh boss rồi bám theo người. Né bằng cách núp sau vật cho đạn đâm vào, hoặc chạy khỏi tầm bay. */
final class MdDanDuoi implements MoDun {
	private static final double CO = 0.6;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int so = l.p.nguyen("so"), song = l.p.nguyen("song");
		double toc = l.p.so("toc");
		int bao = Mau.bao(t, l.bao);
		List<Entity> treo = new ArrayList<>();
		Set<UUID> da = new HashSet<>();
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				double ban = t.boss.getBbWidth() / 2 + 1.2;
				if (i == 0) {
					for (int k = 0; k < so; k++) treo.add(t.vatBao(Ve.khoi(t.w, l.he.khoi(), t.bung().add(cho(k, so, ban, 0)), CO), bao + 2));
					for (ServerPlayer p : t.gan) Chu.nhanh(p, "Đạn sắp đuổi theo. Núp sau vật, hoặc lách lúc đạn gần tới!", ChatFormatting.GOLD);
					Ve.am(t.w, t.bung(), SoundEvents.EVOKER_PREPARE_ATTACK, 2, 1.2);
				}
				if (i < bao) {
					for (int k = 0; k < treo.size(); k++) {
						Vec3 v = t.bung().add(cho(k, so, ban, i * 0.08));
						treo.get(k).setPos(v.x, v.y, v.z);
					}
					if (i % 5 == 0) {
						for (ServerPlayer p : nham(t, toc, song)) Ve.vong(t.w, Ve.bui(l.rgb, 1.4), p.position(), 1.8 - 1.2 * i / bao);
						Ve.am(t.w, t.bung(), SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + 1.0 * i / bao);
					}
					return true;
				}
				dut();
				List<ServerPlayer> ds = nham(t, toc, song);
				if (ds.isEmpty()) return false; // ai cũng đã ra khỏi tầm bay
				List<Mau.Dan> dan = new ArrayList<>();
				for (int k = 0; k < so; k++) {
					ServerPlayer p = ds.get(k % ds.size());
					Vec3 a = t.bung().add(cho(k, so, ban, bao * 0.08));
					Vec3 v = p.position().add(0, 1, 0).subtract(a).normalize().scale(toc);
					dan.add(new Mau.Dan(a, v, t.vatBao(Ve.khoi(t.w, l.he.khoi(), a, CO), song + 2), p, song));
				}
				t.vungTay();
				Ve.am(t.w, t.bung(), l.he.tieng(), 1.4, 0.9);
				t.nen(Mau.bay(t, dan, 0.5, l.he.hat(), p -> {
					if (da.add(p.getUUID())) l.trung(t, p);
				}, c -> Ve.hat(t.w, l.he.hat(), c, 8, 0.3, 0.04)));
				return false;
			}

			@Override
			public void dut() {
				treo.forEach(t::boVat);
				treo.clear();
			}
		};
	}

	private static List<ServerPlayer> nham(Tran t, double toc, int song) {
		return t.gan.stream().filter(p -> trongTam(p.position().distanceTo(t.boss.position()), toc, song)).toList();
	}

	/** Đạn bay được toc x song khối là tắt: người ở xa hơn thế thì không bị nhắm. */
	static boolean trongTam(double xa, double toc, int song) {
		return xa < toc * song;
	}

	/** Chỗ treo viên thứ k quanh bụng boss: chia đều vòng tròn bán kính ban, cao thấp xen kẽ. */
	static Vec3 cho(int k, int so, double ban, double xoay) {
		double g = Math.PI * 2 * k / Math.max(1, so) + xoay;
		return new Vec3(Math.cos(g) * ban, 0.6 + 0.6 * (k % 2), Math.sin(g) * ban);
	}
}
