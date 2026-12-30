package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.Khoi;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** Công trình đã dọn mà bỏ lâu thì quái chiếm lại ở cấp cao hơn; dẹp xong được thưởng mới. Không quay lại cũng không mất gì. */
public final class CcCongTrinhTaiChiem implements CoChe {
	private static final int CAP_TOI_DA = 5, XA = 64;
	private static final String THE = "dq2.cc118";
	private static final Identifier MAU = Identifier.fromNamespaceAndPath("thapdem", "cc_tai_chiem");
	private record Dot(String ten, ServerLevel w, BoundingBox hop, List<Mob> quai, Set<UUID> gop) {}

	@Override
	public void mo(KhungCoChe k) {
		int can = k.nguyen("can_ha", 12), gio = k.nguyen("tran_gio", 2);
		long boLau = k.nguyen("ngay_bo", 3) * 24000L;
		Map<String, Dot> dot = new HashMap<>();
		Map<String, Integer> dem = new HashMap<>();
		k.dongServer(() -> { dot.clear(); dem.clear(); });
		Runnable tan = () -> {
			dot.values().forEach(d -> d.quai().forEach(Entity::discard));
			dot.clear();
		};
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> tan.run()); // quái của đợt không lưu theo thế giới
		Nhip2.moi(200, s -> { if (!k.bat()) tan.run(); }); // tắt công tắc giữa chừng thì dọn đợt đang thả
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> { // con sót của đợt cũ (server sập, vùng ngủ) nạp lên thì xoá
			if (e.entityTags().contains(THE)) Nhip2.sau(1, () -> { if (dot.values().stream().noneMatch(d -> d.quai().contains(e))) e.discard(); });
		});
		CcCongTrinhMangLoiNguyen.theoDoi(k, (p, o) -> {
			if (!o.lon()) return;
			Dot dang = dot.get(o.khoa());
			if (dang != null) {
				Chu.chat(p, o.ten() + " đang bị quái chiếm, còn " + conSong(dang) + " con.", ChatFormatting.RED);
				return;
			}
			if (!k.soTheGioi().has(o.khoa())) {
				if (CcTramBien.daDon(o.khoa(), 0, 1)) ghiSo(k, p, o);
				return;
			}
			JsonObject x = k.soTheGioi().getAsJsonObject(o.khoa());
			if (!biChiem(x.get("t").getAsLong(), nay(p), boLau) || p.level().getDifficulty() == Difficulty.PEACEFUL) {
				moi(k, o.khoa(), nay(p));
				return;
			}
			int cap = capDot(Json2.nguyen(x, "cap", 0));
			List<Mob> quai = tha(p, o, cap);
			if (quai.isEmpty()) return;
			dot.put(o.khoa(), new Dot(o.ten(), p.level(), o.hop(), quai, new HashSet<>()));
			p.level().playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 2, 0.8F);
			Chu.chat(p, o.ten() + " bị quái chiếm lại, cấp " + cap + ". Dẹp hết " + quai.size() + " con để nhận thưởng.", ChatFormatting.RED);
		});
		// mốc "bỏ lâu" tính từ lúc rời đi; đang có đợt chiếm thì giữ nguyên để đợt tan vì đi xa còn dựng lại được
		Noi.RA_CONG_TRINH.add((p, ma, hop, quay, khoa) -> k.sau(1, () -> {
			var o = new CcCongTrinhMangLoiNguyen.O(khoa, ma, hop, p.level().dimension());
			if (dot.containsKey(khoa)) return;
			if (k.soTheGioi().has(khoa)) giuYen(k, khoa, nay(p), boLau);
			else if (o.lon() && CcTramBien.daDon(khoa, 0, 1)) ghiSo(k, p, o); // việc trong đó xong lúc người còn đứng bên trong
		}));
		k.moiNguoi(200, p -> { // đang ở trong thì chưa gọi là bỏ, kể cả ở liền nhiều ngày rồi thoát ra vào lại
			var o = CcCongTrinhMangLoiNguyen.dangO(k, p);
			if (o != null && !dot.containsKey(o.khoa()) && k.soTheGioi().has(o.khoa())) giuYen(k, o.khoa(), nay(p), boLau);
		});
		k.haQuai((p, e, nguon) -> {
			for (Dot d : dot.values()) if (d.quai().contains(e)) {
				d.gop().add(p.getUUID());
				if (conSong(d) > 0) k.nhanh(p, "Đợt chiếm còn " + conSong(d) + " con.", ChatFormatting.RED);
				return;
			}
			var o = CcCongTrinhMangLoiNguyen.dangO(k, p);
			if (o != null && o.lon() && !k.soTheGioi().has(o.khoa()) && CcCongTrinhMangLoiNguyen.laQuai(e) && o.hop().isInside(e.blockPosition()) && dem.merge(o.khoa(), 1, Integer::sum) >= can) ghiSo(k, p, o);
		});
		k.moiNhip(40, s -> dot.entrySet().removeIf(en -> {
			Dot d = en.getValue();
			boolean gan = d.w().players().stream().anyMatch(q -> !q.isSpectator() && d.hop().inflatedBy(XA).isInside(q.blockPosition()));
			// mọi người đi xa, hoặc có con biến mất mà không phải bị hạ hay tự nổ: bỏ đợt, lần vào sau dựng lại
			if (!gan || d.quai().stream().anyMatch(m -> m.isRemoved() && m.getRemovalReason() != Entity.RemovalReason.KILLED && !m.isDeadOrDying() && !(m instanceof Creeper))) {
				d.quai().forEach(Entity::discard);
				for (UUID u : d.gop()) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) Chu.chat(p, "Đợt chiếm ở " + d.ten() + " đã tan. Vào lại để đánh từ đầu.", ChatFormatting.YELLOW);
				return true;
			}
			if (conSong(d) > 0) {
				if (conSong(d) <= 3) for (Mob m : d.quai()) if (m.isAlive()) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
				return false;
			}
			JsonObject x = k.soTheGioi().getAsJsonObject(en.getKey());
			if (x == null) return true;
			Set<UUID> ai = new HashSet<>(d.gop()); // người hạ quái, cộng người đang đứng trong đó
			for (ServerPlayer q : d.w().players()) if (q.isAlive() && !q.isSpectator() && !Guc.dangGuc(q) && d.hop().isInside(q.blockPosition())) ai.add(q.getUUID());
			int cap = capDot(Json2.nguyen(x, "cap", 0));
			if (!ai.isEmpty()) x.addProperty("cap", cap);
			moi(k, en.getKey(), s.overworld().getGameTime());
			for (UUID u : ai) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) {
				Chu.chat(p, "Đã lấy lại " + d.ten() + ".", ChatFormatting.GOLD);
				if (k.tranGio(p, "thuong", 1, gio) > 0) k.qua(p, "nl:than_hon", thuong(cap));
			}
			return true;
		}));
		k.trang("minecraft:crossbow", (p, man) -> {
			man.them(Khoi.dong("Công trình lớn đã dọn mà để lâu sẽ bị quái chiếm lại, mạnh hơn và thưởng nhiều hơn. Quay lại khi nào cũng được."));
			k.soTheGioi().entrySet().stream().sorted(Comparator.comparingLong(e -> e.getValue().getAsJsonObject().get("t").getAsLong())).limit(20).forEach(e -> {
				JsonObject x = e.getValue().getAsJsonObject();
				long t = x.get("t").getAsLong();
				String o = Json2.chu(x, "ten", "Công trình") + " (" + Json2.nguyen(x, "x", 0) + ", " + Json2.nguyen(x, "z", 0) + "): ";
				man.them(biChiem(t, nay(p), boLau) ? Khoi.muc(o + "quái cấp " + capDot(Json2.nguyen(x, "cap", 0)) + " đang chờ").mau("red")
					: Khoi.muc(o + "còn yên khoảng " + ((boLau - (nay(p) - t) + 23999) / 24000) + " ngày trong game"));
			});
		}, (p, nut) -> {});
	}

	private static long nay(ServerPlayer p) { return p.level().getServer().overworld().getGameTime(); }

	private static void moi(KhungCoChe k, String khoa, long luc) {
		if (!k.soTheGioi().has(khoa)) return;
		k.soTheGioi().getAsJsonObject(khoa).addProperty("t", luc);
		k.ghi();
	}

	/** Dời mốc "bỏ lâu" khi nơi đó còn yên; đã bị chiếm mà chưa dẹp (đợt tan, thả không được) thì giữ để lần vào sau dựng lại. */
	private static void giuYen(KhungCoChe k, String khoa, long luc, long boLau) {
		if (!biChiem(k.soTheGioi().getAsJsonObject(khoa).get("t").getAsLong(), luc, boLau)) moi(k, khoa, luc);
	}

	private static void ghiSo(KhungCoChe k, ServerPlayer p, CcCongTrinhMangLoiNguyen.O o) {
		JsonObject x = new JsonObject();
		x.addProperty("ten", o.ten());
		x.addProperty("x", o.hop().getCenter().getX());
		x.addProperty("z", o.hop().getCenter().getZ());
		k.soTheGioi().add(o.khoa(), x);
		moi(k, o.khoa(), nay(p));
	}

	/** Thả đợt quái quanh người vào, chỉ ở chỗ đứng được trong hộp công trình. */
	private static List<Mob> tha(ServerPlayer p, CcCongTrinhMangLoiNguyen.O o, int cap) {
		ServerLevel w = p.level();
		UUID tran = UUID.nameUUIDFromBytes(o.khoa().getBytes(java.nio.charset.StandardCharsets.UTF_8));
		var loai = Json2.dsChu(o.tep(), "quai");
		var r = w.getRandom();
		List<Mob> ra = new ArrayList<>();
		for (int i = 0; i < 80 && ra.size() < soQuai(cap) && SuatQuai.con(tran) > 0; i++) {
			BlockPos c = p.blockPosition().offset(r.nextInt(17) - 8, r.nextInt(5) - 2, r.nextInt(17) - 8);
			if (!o.hop().isInside(c) || c.closerThan(p.blockPosition(), 4) || !dac(w, c.below()) || dac(w, c) || dac(w, c.above()) || !w.getFluidState(c).isEmpty()) continue;
			Vec3 cho = new Vec3(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
			Mob m = loai.isEmpty() ? null : Noi.quai.goi(loai.get(r.nextInt(loai.size())), w, cho, tran);
			if (m == null) {
				m = EntityTypes.HUSK.create(w, EntitySpawnReason.EVENT);
				if (m == null) continue;
				m.snapTo(cho.x, cho.y, cho.z, 0, 0);
				if (!w.addFreshEntity(m)) continue;
				SuatQuai.nhan(tran, m);
			}
			var mau = m.getAttribute(Attributes.MAX_HEALTH);
			if (mau != null) mau.addOrReplacePermanentModifier(new AttributeModifier(MAU, 0.25 * cap, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
			m.setHealth(m.getMaxHealth());
			m.setTarget(p);
			m.addTag(THE);
			m.setPersistenceRequired(); // đánh ở đầu kia công trình thì con ở xa không tự biến mất làm hỏng đợt
			w.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 0.5, m.getZ(), 12, 0.4, 0.5, 0.4, 0.03);
			ra.add(m);
		}
		return ra;
	}

	private static boolean dac(ServerLevel w, BlockPos o) { return !w.getBlockState(o).getCollisionShape(w, o).isEmpty(); }

	private static int conSong(Dot d) { return (int) d.quai().stream().filter(Mob::isAlive).count(); }

	/** Cấp của đợt kế tiếp, từ số cấp đã thắng ghi trong sổ. */
	static int capDot(int daThang) { return Math.clamp(daThang + 1L, 1, CAP_TOI_DA); }

	static boolean biChiem(long luc, long nay, long boLau) { return nay - luc >= boLau; }

	static int soQuai(int cap) { return Math.min(12, 4 + 2 * Math.max(0, cap)); }

	static int thuong(int cap) { return 2 + Math.min(cap, CAP_TOI_DA); }
}
