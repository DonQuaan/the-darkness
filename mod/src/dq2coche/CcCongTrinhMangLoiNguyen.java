package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.Khoi;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Công trình lớn mang một lời nguyền; hạ đủ quái bên trong thì gỡ được và nhận thưởng cao hơn một bậc. */
public final class CcCongTrinhMangLoiNguyen implements CoChe {
	static final String[] TEN = {"bóng tối đè lên mắt", "quái bên trong tự hồi máu", "không dùng được bình thuốc"};

	/** Công trình một người vừa bước vào; ba cơ chế công trình của gói này dùng chung. */
	record O(String khoa, String ma, BoundingBox hop, ResourceKey<Level> chieu) {
		JsonObject tep() { return Objects.requireNonNullElseGet(Kho2.mot("congtrinh", ma), JsonObject::new); }
		String ten() { return Json2.chu(tep(), "ten", "Công trình"); }
		boolean lon() { return CcCongTrinhMangLoiNguyen.lon(Json2.chu(tep(), "kieu", "")); }
		boolean chua(ServerPlayer p) { return p.level().dimension() == chieu && hop.isInside(p.blockPosition()); }
	}

	/** Nhớ công trình người chơi bước vào theo từng cơ chế; vao chạy sau đó một tick, có xét công tắc và bắt lỗi. */
	static void theoDoi(KhungCoChe k, BiConsumer<ServerPlayer, O> vao) {
		Noi.VAO_CONG_TRINH.add((p, ma, hop, quay, khoa) -> k.sau(1, () -> {
			if (p.isRemoved()) return;
			O o = new O(khoa, ma, hop, p.level().dimension());
			k.quen(p, "o");
			k.nho(p, "o", () -> o);
			vao.accept(p, o);
		}));
	}

	static O dangO(KhungCoChe k, ServerPlayer p) {
		O o = k.nho(p, "o", () -> null);
		return o != null && o.chua(p) ? o : null;
	}

	/** Quái thù địch, kể cả loài 2.0 mượn thân hiền (vẹt, sói...). */
	static boolean laQuai(Entity e) { return e instanceof Enemy || !Noi.quai.ma(e).isEmpty(); }

	@Override
	public void mo(KhungCoChe k) {
		int can = k.nguyen("can_ha", 12), gio = k.nguyen("tran_gio", 3);
		long nghi = k.nguyen("ngay_nghi", 3) * 24000L;
		float hoiMau = (float) k.so("hoi_mau", 1);
		Map<String, Integer> dem = new HashMap<>();
		k.dongServer(dem::clear);
		theoDoi(k, (p, o) -> {
			if (!o.lon()) return;
			int l = nguyen(k, p, o, nghi);
			String cach = Json2.chu(o.tep(), "kieu", "").equals("san_boss") ? " quái bên trong, hoặc hạ chủ tướng ở đây, để gỡ." : " quái bên trong để gỡ.";
			Chu.chat(p, l < 0 ? o.ten() + ": lời nguyền đã gỡ, nơi này còn yên một thời gian." : o.ten() + " mang lời nguyền: " + TEN[l] + ". Hạ " + can + cach,
				l < 0 ? ChatFormatting.GREEN : ChatFormatting.LIGHT_PURPLE);
		});
		k.moiNguoi(20, p -> {
			O o = dangO(k, p);
			int l = o == null ? -1 : nguyen(k, p, o, nghi);
			if (l == 0) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, true, false));
		});
		// cộng máu thẳng: hiệu ứng hồi phục của game không ăn vào xác sống và xương; gom một lượt để đông người không hồi gấp bội
		k.moiNhip(20, s -> {
			Set<Mob> hoi = new HashSet<>();
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				O o = dangO(k, p);
				if (o != null && p.isAlive() && !p.isSpectator() && nguyen(k, p, o, nghi) == 1) hoi.addAll(p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16),
					m -> laQuai(m) && !m.entityTags().contains("dqboss") && o.hop().isInside(m.blockPosition())));
			}
			for (Mob m : hoi) if (m.isAlive() && m.getHealth() < m.getMaxHealth() && m.level() instanceof ServerLevel w) {
				m.heal(hoiMau);
				w.sendParticles(ParticleTypes.HEART, m.getX(), m.getY() + m.getBbHeight() + 0.3, m.getZ(), 1, 0.2, 0.1, 0.2, 0);
			}
		});
		k.dungMon((p, tay, mon) -> {
			O o = dangO(k, p);
			if (o == null || !mon.has(DataComponents.POTION_CONTENTS) || nguyen(k, p, o, nghi) != 2) return InteractionResult.PASS;
			k.nhanh(p, "Lời nguyền ở đây không cho dùng bình thuốc.", ChatFormatting.LIGHT_PURPLE);
			return InteractionResult.FAIL;
		});
		k.haQuai((p, e, nguon) -> {
			O o = dangO(k, p);
			boolean chuTuong = e.entityTags().contains("dqboss");
			if (o == null || !chuTuong && !laQuai(e) || !o.hop().isInside(e.blockPosition()) || nguyen(k, p, o, nghi) < 0) return;
			int n = dem.merge(o.khoa(), chuTuong ? can : 1, Integer::sum); // hạ chủ tướng là dọn xong sân
			if (n < can) {
				k.nhanh(p, "Gỡ lời nguyền: " + n + "/" + can, ChatFormatting.LIGHT_PURPLE);
				return;
			}
			dem.remove(o.khoa());
			JsonObject x = new JsonObject();
			x.addProperty("t", p.level().getServer().overworld().getGameTime());
			x.addProperty("lan", Json2.nguyen(muc(k, o.khoa()), "lan", 0) + 1);
			k.soTheGioi().add(o.khoa(), x);
			k.ghi();
			for (ServerPlayer q : p.level().players()) if (o.chua(q) && q.isAlive() && !q.isSpectator() && !Guc.dangGuc(q)) {
				Chu.chat(q, "Lời nguyền ở " + o.ten() + " đã tan.", ChatFormatting.GOLD);
				if (k.tranGio(q, "thuong", 1, gio) > 0) k.qua(q, "nl:tro_canh", thuong(Json2.nguyen(o.tep(), "hang_ruong", 0)));
			}
		});
		k.trang("minecraft:wither_skeleton_skull", (p, man) -> {
			man.them(Khoi.dong("Công trình lớn mang một lời nguyền. Hạ " + can + " quái bên trong (sân đấu thì hạ chủ tướng cũng được) để gỡ và nhận thưởng cao hơn một bậc."));
			O o = dangO(k, p);
			int l = o == null ? -1 : nguyen(k, p, o, nghi), n = o == null ? 0 : dem.getOrDefault(o.khoa(), 0);
			man.them(l < 0 ? Khoi.dong("Chỗ bạn đứng không có lời nguyền nào đang chạy.").mau("green")
				: Khoi.thanh("Lời nguyền: " + TEN[l] + " (" + n + "/" + can + ")", (double) n / can).mau("light_purple"));
		}, (p, nut) -> {});
	}

	/** Lời nguyền đang chạy ở công trình này: số trong TEN, -1 khi không có. */
	private static int nguyen(KhungCoChe k, ServerPlayer p, O o, long nghi) {
		JsonObject x = muc(k, o.khoa());
		boolean yen = x.has("t") && conYen(x.get("t").getAsLong(), p.level().getServer().overworld().getGameTime(), nghi);
		return !o.lon() || yen ? -1 : luat(o.khoa(), Json2.nguyen(x, "lan", 0));
	}

	private static JsonObject muc(KhungCoChe k, String khoa) { return k.soTheGioi().has(khoa) ? k.soTheGioi().getAsJsonObject(khoa) : new JsonObject(); }

	static boolean lon(String kieu) { return !kieu.isEmpty() && !kieu.equals("lang") && !kieu.equals("bia"); }

	/** Giữ nguyên theo công trình, gỡ một lần thì lần sau đổi sang lời nguyền khác. */
	static int luat(String khoa, int lan) { return Math.floorMod(khoa.hashCode() + lan, TEN.length); }

	static boolean conYen(long luc, long nay, long nghi) { return nay - luc < nghi; }

	static int thuong(int hang) { return 4 * (hang + 1) + 4; }
}
