package dq2raid;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Moc;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dqboss.DqBoss;
import dqchung.Guc;
import dqchung.HoSo;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.EndCrystalItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Giữ người và quái trong sân raid: quái lọt ra hay kẹt thì về cửa, người rơi thì về bệ, bước ra mép thì bị đẩy vào; không ai đụng được khối
 * của chiều sân; chết trong trận thì đứng dậy ở bệ, hết lượt thì xem tới hết trận.
 * Nổ không phá khối của sân, và khối của sân vỡ vì lý do nào khác (quái phá đường, lá rụng) cũng không rơi ra món: sân mượn không phải chỗ lấy khối.
 * Sân hỏng chỗ nào thì lần mượn sau được dán lại.
 */
final class SanRaid implements Goi2, MoRaid.Nghe {
	/** Sân bát giác: max(|x|, |z|) không quá CANH và |x| + |z| không quá CHEO, tính theo ô quanh tâm. */
	static final int CANH = 44, CHEO = 62;
	/** Khuôn sân thật khoét ở mỗi cửa một hốc có sàn, lấn qua tường thêm HOC_SAU ô, rộng HOC_RONG ô mỗi bên trục cửa. */
	static final int HOC_SAU = 2, HOC_RONG = 3;
	/** Thấp hơn chỗ đứng ở tâm quá chừng này là rơi khỏi sân. */
	static final int SAU_SAN = 6;
	/** Lọt ra xa hơn chừng này thì đẩy không còn tác dụng (đã ở sau tường): đưa thẳng về bệ. */
	static final int XA = 6;
	/** Người đang xem bay ra rìa được thêm chừng này. */
	private static final int XA_XEM = 20;
	/** Quái đứng quanh một chỗ mà không đánh tới ai chừng này tick là kẹt. */
	static final int HAN_KET = 400;
	/** Quái vừa thôi đập công sự hay thôi việc của đợt còn chừng này tick để với tới người trước khi bị coi là kẹt. */
	static final int CHO_SAU_BAN = 100;
	/** Con đang bị kéo đứng trong chừng này khối quanh đích chiến dịch là đã tới chỗ làm việc, gồm cả con chen vòng ngoài. */
	static final double TAM_VIEC = 8;
	static final int LUOT = 3;
	/**
	 * Vex lượn ngẫu nhiên trong ô 15 x 15 quanh chỗ nó đứng, phantom lượn vòng bán kính tới 15 quanh tâm của nó: giữ chỗ ấy cách tâm sân không
	 * quá chừng này khối thì quỹ đạo không thò ra ngoài.
	 */
	static final double TAM_VEX = 32, TAM_PHANTOM = 26;
	/**
	 * Vex chọn chỗ cao thấp hơn tâm lượn tới 5 khối và bay xuyên sàn: để tâm ấy tụt theo nó thì nó chìm dần tới khi bị coi là rơi khỏi sân. Giữ tâm
	 * từ mặt sàn tới chừng này khối phía trên (cửa và bệ cao nhất cao hơn mặt sàn 5).
	 */
	static final double CAO_VEX = 8;
	/** Đích mà thân không cho quên bằng lối công khai; null khi game đổi tên trường, khi ấy con quái chỉ còn bị đưa về như cũ. */
	static final @Nullable Field DICH_PHANTOM = truong(Phantom.class, "moveTargetPoint"), NEO_PHANTOM = truong(Phantom.class, "anchorPoint"),
		DICH_DOI = truong(net.minecraft.world.entity.ambient.Bat.class, "targetPosition");
	/** Hồ sơ: kiểu chơi trước khi chuyển sang xem, cộng 1; 0 là không đang xem. */
	private static final String KHOA_XEM = "raid2.xem";
	private static final String KHOA = "raid-san";
	private static final ResourceKey<Level> CHIEU = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("thapdem", "san"));

	/** Chỗ một con quái đứng lần cuối nó còn đi lại, và từ lúc nào. */
	static final class Neo {
		private Vec3 cho, moc;
		private int tu, tienLuc;

		Neo(Vec3 cho, int nay) {
			dat(cho, nay);
		}

		void dat(Vec3 cho, int nay) {
			this.cho = cho;
			tu = nay;
			moc = cho;
			tienLuc = nay;
		}

		/**
		 * Ghi bước tiến và trả số tick từ lần cuối nó nhích được một khối. Chỉ đo mặt ngang: con kẹt vào tường cứ nhảy tại chỗ thì chưa phải đang đi.
		 */
		int khongTien(Vec3 nayO, int nay) {
			if (ngang(nayO, moc) >= 1) {
				moc = nayO;
				tienLuc = nay;
			}
			return nay - tienLuc;
		}

		/** Đòn của nó tới được người, dù người ấy có mất máu hay không: chưa phải kẹt. */
		void trung(int nay) {
			tu = nay;
		}

		/** Đang đập công sự, đập lõi hay được việc của đợt kéo đi: đứng yên lúc này là đúng việc. */
		void ban(int nay) {
			tu = Math.max(tu, nay - HAN_KET + CHO_SAU_BAN);
		}

		/** Đi xa quá 2 khối thì tính lại từ chỗ mới. */
		boolean ket(Vec3 nayO, int nay) {
			if (nayO.distanceToSqr(cho) > 4) {
				dat(nayO, nay);
				return false;
			}
			return nay - tu >= HAN_KET;
		}
	}

	record Dich(Vec3 cho, double toc) {}

	/** Trạng thái của một trận, cất trong ngăn riêng của trận nên tự mất khi trận xong. */
	private static final class So {
		final Map<UUID, Mob> quai = new HashMap<>();
		final Map<UUID, Neo> neo = new HashMap<>();
		/** Đích bay gần nhất còn trong sân của từng con vex. */
		final Map<UUID, Dich> dich = new HashMap<>();
		/** Số lần đã chết trong trận. */
		final Map<UUID, Integer> chet = new HashMap<>();
		/** Đã hết lượt đứng dậy. */
		final Set<UUID> xem = new HashSet<>();
		boolean nga;
	}

	/** Trận đang chạy, để biết con quái vừa đổi xác thuộc sổ nào. */
	private static MoRaid.@Nullable Tran dang;
	/** Người còn dấu xem mà chưa rời chiều sân: số giây đã đợi. */
	private static final Map<UUID, Integer> CHO_TRA = new HashMap<>();

	// ---------- Tính toán thuần ----------
	static boolean trongSan(double x, double z, Vec3 tam, int noi) {
		int dx = Math.abs(Mth.floor(x) - Mth.floor(tam.x)), dz = Math.abs(Mth.floor(z) - Mth.floor(tam.z));
		return Math.max(dx, dz) <= CANH + noi && dx + dz <= CHEO + noi || Math.min(dx, dz) <= HOC_RONG && Math.max(dx, dz) <= CANH + HOC_SAU + noi;
	}

	static boolean duoiSan(double y, Vec3 tam) {
		return y < tam.y - SAU_SAN;
	}

	/**
	 * Chỗ này có phải một chỗ bay tới được trong sân không. Dưới mặt sàn mà bên dưới còn khối đỡ là lòng hào, vẫn trong sân; bên dưới trống không
	 * là khoảng không dưới gầm. ran: ô này có khối cứng.
	 */
	static boolean dichTrongSan(Vec3 dich, Vec3 tam, Predicate<BlockPos> ran) {
		if (!trongSan(dich.x, dich.z, tam, 0)) return false;
		if (dich.y >= tam.y) return true;
		BlockPos o = BlockPos.containing(dich);
		for (int y = o.getY(); y >= Mth.floor(tam.y) - SAU_SAN; y--) if (ran.test(o.atY(y))) return true;
		return false;
	}

	private static double ngang(Vec3 a, Vec3 b) {
		return (a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z);
	}

	/** Chỗ gần nhất theo mặt ngang; -1 khi danh sách rỗng. */
	static int ganNhat(List<Vec3> ds, Vec3 cho) {
		int chon = -1;
		for (int i = 0; i < ds.size(); i++) if (chon < 0 || ngang(ds.get(i), cho) < ngang(ds.get(chon), cho)) chon = i;
		return chon;
	}

	/** Cửa gần người nhất. Bỏ cửa mà con quái đang đứng sẵn (đưa về đó là vẫn kẹt), trừ khi không còn cửa nào khác. */
	static int cuaGanNguoi(List<Vec3> cua, List<Vec3> nguoi, Vec3 quai) {
		if (nguoi.isEmpty()) return ganNhat(cua, quai);
		int chon = -1;
		double gan = Double.MAX_VALUE;
		for (int i = 0; i < cua.size(); i++) {
			Vec3 c = cua.get(i);
			if (cua.size() > 1 && ngang(c, quai) < 9) continue;
			double d = nguoi.stream().mapToDouble(n -> ngang(n, c)).min().orElse(Double.MAX_VALUE);
			if (d < gan) {
				gan = d;
				chon = i;
			}
		}
		return chon;
	}

	/** Bệ mà con quái gần nó nhất vẫn ở xa nhất; không có quái thì bệ đầu. */
	static int beXaQuai(List<Vec3> be, List<Vec3> quai) {
		int chon = 0;
		double xa = -1;
		for (int i = 0; i < be.size(); i++) {
			Vec3 b = be.get(i);
			double d = quai.stream().mapToDouble(q -> ngang(q, b)).min().orElse(Double.MAX_VALUE);
			if (d > xa) {
				xa = d;
				chon = i;
			}
		}
		return chon;
	}

	/** Lần chết thứ lan có còn được đứng dậy đánh tiếp không. */
	static boolean conLuot(int lan) {
		return lan <= LUOT;
	}

	/** Rơi khỏi sân mất một phần năm máu tối đa, nhưng không chết vì nó. */
	static float mauSauRoi(float mau, float toiDa) {
		return Math.max(Math.min(mau, 1), mau - toiDa * 0.2f);
	}

	/** Vận tốc đẩy nhẹ về phía tâm. */
	static Vec3 dayVao(Vec3 cho, Vec3 tam) {
		Vec3 v = new Vec3(tam.x - cho.x, 0, tam.z - cho.z).normalize().scale(0.45);
		return new Vec3(v.x, 0.15, v.z);
	}

	/** Đồ mà dùng lên sân là đặt, múc, đốt, làm nổ hay làm mọc khối. */
	static boolean camDat(Item mon) {
		return mon instanceof BlockItem || mon instanceof BucketItem || mon instanceof FlintAndSteelItem || mon instanceof FireChargeItem
			|| mon instanceof EndCrystalItem || mon instanceof BoneMealItem;
	}

	// ---------- Đăng ký ----------
	@Override
	public void dangKy() {
		MoRaid.NGHE.add(this);
		Moc.HOI_SINH.add(SanRaid::hoiSinh);
		Nhip2.HOI_SINH.add(SanRaid::daHoiSinh);
		// hỏi lúc đòn tới người, không đợi người mất máu: cả bầy cùng đánh một người thì phần lớn đòn rơi vào nửa giây miễn sát thương sau nhát trước
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((nan, nguon, st) -> {
			if (nan instanceof ServerPlayer p && nguon.getEntity() instanceof Mob ke) {
				MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
				if (t != null && so(t).neo.get(ke.getUUID()) instanceof Neo n) n.trung(Nhip2.tick());
			}
			return true;
		});
		PlayerBlockBreakEvents.BEFORE.register((w, ai, o, khoi, be) -> {
			if (!cam(w)) return true;
			if (ai instanceof ServerPlayer p) Chu.nhanh(p, "Khối trong sân đấu không phá được.", ChatFormatting.YELLOW);
			return false;
		});
		Noi.CHAN_NO.add((w, o) -> cam(w));
		// bảng loot có khối đi kèm là của khối bị phá; món rơi từ xác quái và đồ người chơi ném hay rơi lúc chết không qua đây
		LootTableEvents.MODIFY_DROPS.register((bang, c, mon) -> {
			if (cam(c.getLevel()) && c.hasParameter(LootContextParams.BLOCK_STATE)) mon.clear();
		});
		Nhip2.DUNG_KHOI.add(SanRaid::dungKhoi);
		Nhip2.DUNG_MON.add((p, tay, mon) -> mon.getItem() instanceof BucketItem && cam(p.level()) ? tuChoi(p) : InteractionResult.PASS);
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> {
			if (dang != null && so(dang).quai.remove(cu.getUUID()) != null) so(dang).quai.put(moi.getUUID(), moi);
		});
		Nhip2.moi(1, x -> giuVex()); // gói quái đăng ký trước gói này nên đích nết vừa đặt được xem lại ngay trong tick ấy, trước khi con vex kịp bay
		Nhip2.moiNguoi(20, SanRaid::traSauTran);
		Nhip2.RA.add(p -> CHO_TRA.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			dang = null;
			CHO_TRA.clear();
		});
	}

	private static So so(MoRaid.Tran t) {
		return (So) t.nho().computeIfAbsent(KHOA, k -> new So());
	}

	// ---------- Khối của sân ----------
	private static boolean cam(Level w) {
		return w.dimension() == CHIEU && Bat.co("raid2");
	}

	private static InteractionResult dungKhoi(ServerPlayer p, InteractionHand tay, BlockHitResult o) {
		ItemStack mon = p.getItemInHand(tay);
		if (!cam(p.level()) || !camDat(mon.getItem())) return InteractionResult.PASS;
		// cà rốt, khoai, quả mọng vừa là đồ ăn vừa là mầm cây; game cho ăn qua chính cú bấm vào khối, nên chỗ không mọc được thì phải để qua
		if (mon.getItem() instanceof BlockItem b && mon.has(DataComponents.CONSUMABLE)
			&& !b.getBlock().defaultBlockState().canSurvive(p.level(), new BlockPlaceContext(p, tay, mon, o).getClickedPos())) return InteractionResult.PASS;
		return tuChoi(p);
	}

	private static InteractionResult tuChoi(ServerPlayer p) {
		p.containerMenu.sendAllDataToRemote(); // máy người chơi đã tự trừ món đang cầm, gửi lại túi cho khớp
		Chu.nhanh(p, "Trong sân đấu không đặt hay đốt khối được.", ChatFormatting.YELLOW);
		return InteractionResult.FAIL;
	}

	// ---------- Trận gọi ----------
	@Override
	public void quaiSinh(MoRaid.Tran t, Mob m) {
		dang = t;
		so(t).quai.put(m.getUUID(), m);
	}

	@Override
	public void quaiHa(MoRaid.Tran t, LivingEntity m, @Nullable ServerPlayer p) {
		So s = so(t);
		s.quai.remove(m.getUUID());
		s.neo.remove(m.getUUID());
		s.dich.remove(m.getUUID());
	}

	@Override
	public void nhip(MoRaid.Tran t, int tuoi) {
		dang = t;
		if (t.san() == null || !t.san().xong()) return;
		giuQuai(t);
		giuNguoi(t);
	}

	@Override
	public void het(MoRaid.Tran t, MoRaid.KetQua kq) {
		so(t).nga = true;
		traNguoiXem(t);
	}

	@Override
	public void don(MoRaid.Tran t) {
		traNguoiXem(t);
		if (dang == t) dang = null;
	}

	// ---------- Quái ----------
	private static void giuQuai(MoRaid.Tran t) {
		List<Vec3> cua = t.san().cua();
		if (cua.isEmpty()) return;
		So s = so(t);
		Vec3 tam = t.san().tam();
		List<Vec3> nguoi = t.nguoi().stream().filter(p -> !p.isCreative() && !Guc.dangGuc(p)).map(ServerPlayer::position).toList();
		int nay = Nhip2.tick();
		Vec3 dich = dichChienDich(t);
		for (Iterator<Mob> it = s.quai.values().iterator(); it.hasNext();) {
			Mob m = it.next();
			if (m.isRemoved() || !m.isAlive()) {
				s.neo.remove(m.getUUID());
				s.dich.remove(m.getUUID());
				it.remove();
				continue;
			}
			if (m.level() != t.w()) continue;
			keoTam(m, tam);
			Vec3 cho = m.position();
			Neo neo = s.neo.computeIfAbsent(m.getUUID(), k -> new Neo(cho, nay));
			int khongTien = neo.khongTien(cho, nay);
			int chon = -1;
			if (!trongSan(cho.x, cho.z, tam, noi(m, tam)) || duoiSan(cho.y, tam)) chon = ganNhat(cua, cho);
			else if (nguoi.isEmpty()) neo.dat(cho, nay);
			else {
				// ChienDich và LoiThanh chạy trước lớp này trong cùng nhịp và gắn thẻ KeoQuai lên con họ kéo. Con đập công sự hay đập lõi thì đang vung tay.
				// Chỉ không mục tiêu, không đường đi thì chưa phải bận: thân thú không ai dắt đứng như thế mãi.
				if (dangBan(m.isSwinging(), m.entityTags(), cho, dich, khongTien)) neo.ban(nay);
				if (neo.ket(cho, nay)) chon = cuaGanNguoi(cua, nguoi, cho);
			}
			if (chon < 0) continue;
			Vec3 toi = cua.get(chon);
			m.stopRiding();
			m.teleportTo(toi.x, toi.y, toi.z);
			quenDich(m, toi);
			s.dich.remove(m.getUUID());
			m.setDeltaMovement(Vec3.ZERO);
			m.resetFallDistance();
			neo.dat(toi, nay);
			t.w().sendParticles(ParticleTypes.PORTAL, toi.x, toi.y + 1, toi.z, 20, 0.3, 0.6, 0.3, 0.1);
			t.w().playSound(null, toi.x, toi.y, toi.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1, 0.7f); // nghe được là có con vừa ra ở cửa
		}
	}

	/**
	 * Vex bay xuyên khối nên nết trốn sáng, giữ khoảng cách hay chạy trốn hay chỉ nó ra sau tường hoặc xuống gầm sân: sân sáng đều, chỗ tối hơn chỉ có
	 * ở đó. Để mặc thì nó lọt ra, bị đưa về cửa, rồi lại lọt ra, người chơi chỉ thấy nó chớp nháy ở cửa. Xem đích mỗi tick, chỉ với vex của trận.
	 */
	private static void giuVex() {
		MoRaid.Tran t = dang;
		if (t == null || t.san() == null || !t.san().xong()) return;
		So s = so(t);
		if (s.quai.isEmpty()) return;
		ServerLevel w = t.w();
		Vec3 tam = t.san().tam();
		Predicate<BlockPos> ran = o -> !w.isLoaded(o) || !w.getBlockState(o).getCollisionShape(w, o).isEmpty();
		for (Mob m : s.quai.values()) if (m instanceof Vex && m.isAlive() && !m.isRemoved() && m.level() == w) giuDich(m, tam, ran, s.dich);
	}

	/** Đích trong sân thì nhớ lại; đích ngoài sân thì bay tiếp tới đích vừa nhớ (cú lao vào người không bị đứt), chưa có đích nào thì thôi bay. */
	static void giuDich(Mob m, Vec3 tam, Predicate<BlockPos> ran, Map<UUID, Dich> nho) {
		var lai = m.getMoveControl();
		if (!lai.hasWanted()) {
			nho.remove(m.getUUID());
			return;
		}
		Vec3 dich = new Vec3(lai.getWantedX(), lai.getWantedY(), lai.getWantedZ());
		if (dichTrongSan(dich, tam, ran)) {
			nho.put(m.getUUID(), new Dich(dich, lai.getSpeedModifier()));
			return;
		}
		Dich cu = nho.get(m.getUUID());
		if (cu == null) lai.setWait();
		else lai.setWantedPosition(cu.cho.x, cu.cho.y, cu.cho.z, cu.toc);
	}

	/**
	 * Quái được lọt ra mép bao xa mới bị đưa về. Vex bay xuyên tường: đích còn trong sân thì quá đà qua mép nó tự vòng lại, đang đánh người đứng
	 * sát tường mà bị kéo về cửa là mất lượt oan; đích ở ngoài (kẻ cắp chạy trốn) thì không được nới. Con khác bị tường chặn; một ô thêm là khe
	 * trước song sắt ở lưng cửa, con dơi áp vào song vẫn chưa ra khỏi sân.
	 */
	static int noi(Mob m, Vec3 tam) {
		return m instanceof Vex && (!m.getMoveControl().hasWanted() || trongSan(m.getMoveControl().getWantedX(), m.getMoveControl().getWantedZ(), tam, 0)) ? XA : 1;
	}

	static boolean dangKeo(Set<String> the) {
		for (String t : the) if (t.startsWith(KeoQuai.THE)) return true;
		return false;
	}

	/**
	 * Đứng yên lúc này có phải đúng việc không. Con đang bị kéo chỉ được tính là bận khi trong HAN_KET tick vừa rồi còn nhích được, để con vướng
	 * giữa đường vẫn được đưa về cửa; con đã tới quanh đích của chiến dịch thì gặm lõi hay chắn xe không cần vung tay, đứng đó là đúng việc.
	 */
	static boolean dangBan(boolean vungTay, Set<String> the, Vec3 cho, @Nullable Vec3 dich, int khongTien) {
		return vungTay || dangKeo(the) && (khongTien < HAN_KET || dich != null && cho.distanceToSqr(dich) <= TAM_VIEC * TAM_VIEC);
	}

	/** Chỗ chiến dịch đang kéo quái tới (lõi, xe); null khi đợt này không kéo đi đâu. */
	private static @Nullable Vec3 dichChienDich(MoRaid.Tran t) {
		ChienDich.Cuoc c = ChienDich.cuoc(t);
		if (c == null || !c.dang || !(c.luat.dich() instanceof LuatCD.Cho o)) return null;
		return new Vec3(o.x(), o.y(), o.z());
	}

	/** Sau khi đưa về cửa: quên đích cũ còn nằm ngoài sân, không thì tick sau thân lại bay hay bò ra đúng chỗ ấy. */
	static void quenDich(Mob m, Vec3 cua) {
		m.getNavigation().stop();
		m.getMoveControl().setWait(); // vex, ong, vẹt, slime đi theo lệnh này: đặt về chờ là quên đích
		// nhện: stop() không xoá chỗ nó đang leo tới; tính đường tới chính chỗ đang đứng thì đích cũ bị thay
		if (m.getNavigation() instanceof WallClimberNavigation n) n.createPath(m.blockPosition(), 0);
		// phantom không nhìn MoveControl mà lái theo điểm riêng; dơi giữ điểm ngẫu nhiên cũ tới khi tới nơi hay đổi ý
		if (m instanceof Phantom) ghiTruong(DICH_PHANTOM, m, cua);
		else if (m instanceof net.minecraft.world.entity.ambient.Bat) ghiTruong(DICH_DOI, m, null);
	}

	/** Chỗ cũ khi cách tâm không quá r theo mặt ngang, xa hơn thì kéo vào đúng r, giữ độ cao. */
	static Vec3 keoVao(Vec3 cho, Vec3 tam, double r) {
		double xa = Math.sqrt(ngang(cho, tam));
		return xa <= r ? cho : new Vec3(tam.x + (cho.x - tam.x) * r / xa, cho.y, tam.z + (cho.z - tam.z) * r / xa);
	}

	/** Vex và phantom tự chọn chỗ bay quanh một tâm: kéo tâm ấy vào đủ sâu để chúng không lượn ra khỏi sân. */
	static void keoTam(Mob m, Vec3 tam) {
		if (m instanceof Vex v) {
			Vec3 o = keoVao(v.position(), tam, TAM_VEX);
			v.setBoundOrigin(BlockPos.containing(o.x, Math.clamp(o.y, tam.y, tam.y + CAO_VEX), o.z));
		} else if (m instanceof Phantom && doc(NEO_PHANTOM, m) instanceof BlockPos o)
			ghiTruong(NEO_PHANTOM, m, BlockPos.containing(keoVao(Vec3.atLowerCornerOf(o), tam, TAM_PHANTOM)));
	}

	private static @Nullable Field truong(Class<?> lop, String ten) {
		try {
			Field f = lop.getDeclaredField(ten);
			f.setAccessible(true);
			return f;
		} catch (NoSuchFieldException | RuntimeException e) {
			Khoi2.LOG.warn("[Raid2] khong mo duoc {}.{}: {}", lop.getSimpleName(), ten, e.toString());
			return null;
		}
	}

	private static @Nullable Object doc(@Nullable Field f, Object ai) {
		try {
			return f == null ? null : f.get(ai);
		} catch (IllegalAccessException e) {
			return null;
		}
	}

	private static void ghiTruong(@Nullable Field f, Object ai, @Nullable Object giaTri) {
		if (f == null) return;
		try {
			f.set(ai, giaTri);
		} catch (IllegalAccessException e) {
			Khoi2.LOG.warn("[Raid2] khong ghi duoc {}: {}", f.getName(), e.toString());
		}
	}

	// ---------- Người ----------
	private static void giuNguoi(MoRaid.Tran t) {
		So s = so(t);
		Vec3 tam = t.san().tam();
		ServerLevel w = t.w();
		for (UUID u : t.doi()) {
			if (!(w.getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p) || !p.isAlive()) continue;
			if (p.isSpectator()) {
				if (s.xem.contains(u) && !s.nga && (p.level() != w || !trongSan(p.getX(), p.getZ(), tam, XA_XEM) || duoiSan(p.getY(), tam))) dich(p, w, tam.add(0, 12, 0), tam);
				continue;
			}
			if (p.level() != w || p.isCreative()) continue;
			if (duoiSan(p.getY(), tam)) vot(p, t);
			else if (!trongSan(p.getX(), p.getZ(), tam, XA)) {
				veBe(p, t);
				Chu.chat(p, "Bạn lọt ra ngoài sân nên được đưa về bệ.", ChatFormatting.YELLOW);
			} else if (!trongSan(p.getX(), p.getZ(), tam, 0) && !Guc.dangGuc(p)) day(p, w, tam);
		}
	}

	/** Người rơi xuống khoảng không: kéo về bệ gần nhất. Người đang gục cũng kéo, để lại là chết hẳn, nhưng không trừ máu của họ. */
	private static void vot(ServerPlayer p, MoRaid.Tran t) {
		boolean guc = Guc.dangGuc(p);
		veBe(p, t);
		if (!guc) p.setHealth(mauSauRoi(p.getHealth(), p.getMaxHealth()));
		t.w().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1, 1);
		Chu.chat(p, guc ? "Bạn rơi khỏi sân và được kéo về bệ." : "Bạn rơi khỏi sân, được kéo về bệ và mất một phần năm máu.", ChatFormatting.YELLOW);
	}

	private static void veBe(ServerPlayer p, MoRaid.Tran t) {
		List<Vec3> be = t.san().be();
		int i = ganNhat(be, p.position());
		dich(p, t.w(), i < 0 ? t.san().tam() : be.get(i), t.san().tam());
	}

	private static void day(ServerPlayer p, ServerLevel w, Vec3 tam) {
		Vec3 v = dayVao(p.position(), tam);
		Entity x = p.getRootVehicle();
		x.setDeltaMovement(v);
		x.needsSync = true;
		if (p.connection != null) p.connection.send(new ClientboundSetEntityMotionPacket(x.getId(), v));
		w.sendParticles(p, ParticleTypes.END_ROD, false, false, p.getX(), p.getY() + 1, p.getZ(), 14, 0.4, 0.6, 0.4, 0.02);
		Chu.nhanh(p, "Hết sân rồi, quay vào trong.", ChatFormatting.YELLOW);
	}

	private static float huong(Vec3 tu, Vec3 toi) {
		return (float) Math.toDegrees(Math.atan2(tu.x - toi.x, toi.z - tu.z));
	}

	private static void dich(ServerPlayer p, ServerLevel w, Vec3 cho, Vec3 tam) {
		p.stopRiding();
		p.teleportTo(w, cho.x, cho.y, cho.z, Set.of(), huong(cho, tam), 0, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
	}

	// ---------- Chết trong trận ----------
	private static @Nullable TeleportTransition hoiSinh(ServerPlayer p, TeleportTransition.PostTeleportTransition sau) {
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		if (t == null || t.san() == null || p.level() != t.w()) return null; // p còn là thực thể vừa chết: chiều của nó là chỗ chết
		So s = so(t);
		Vec3 tam = t.san().tam();
		List<Vec3> be = t.san().be();
		Vec3 cho = be.isEmpty() ? tam : be.get(beXaQuai(be, choQuai(t.w(), s, be)));
		if (!s.nga && !conLuot(s.chet.merge(p.getUUID(), 1, Integer::sum))) s.xem.add(p.getUUID());
		t.w().getChunk(BlockPos.containing(cho));
		return new TeleportTransition(t.w(), cho, Vec3.ZERO, huong(cho, tam), 0, sau);
	}

	/** Quái của trận, thêm trùm và lính trùm đứng quanh các bệ (bộ máy boss tự giữ sổ của chúng). */
	private static List<Vec3> choQuai(ServerLevel w, So s, List<Vec3> be) {
		List<Vec3> ra = new ArrayList<>();
		for (Mob m : s.quai.values()) if (m.isAlive() && m.level() == w) ra.add(m.position());
		for (Vec3 b : be) for (Mob m : w.getEntitiesOfClass(Mob.class, new AABB(b, b).inflate(16), x -> x.isAlive() && x.entityTags().contains(DqBoss.THE))) ra.add(m.position());
		return ra;
	}

	private static void daHoiSinh(ServerPlayer p) {
		MoRaid.Tran t = MoRaid.cua.apply(p.getUUID());
		if (t == null || p.level() != t.w()) return;
		So s = so(t);
		if (s.nga) return;
		if (!s.xem.contains(p.getUUID())) {
			int con = Math.max(0, LUOT - s.chet.getOrDefault(p.getUUID(), 0));
			Chu.chat(p, con > 0 ? "Bạn đứng dậy ở bệ. Còn " + con + " lần đứng dậy trong trận này." : "Bạn đứng dậy ở bệ. Đây là lượt cuối, chết thêm lần nữa là chỉ còn ngồi xem.",
				ChatFormatting.YELLOW);
			return;
		}
		if (HoSo.docSo(p, KHOA_XEM) == 0) HoSo.ghiSo(p, KHOA_XEM, p.gameMode().getId() + 1);
		p.setGameMode(GameType.SPECTATOR);
		Chu.chat(p, "Hết lượt đứng dậy. Bạn bay xem tới khi trận ngã ngũ, không mất món nào.", ChatFormatting.YELLOW);
	}

	// ---------- Trả kiểu chơi cho người xem ----------
	/** Trận ngã ngũ: người đang xem về đứng ở bệ rồi mới được trả lại kiểu chơi, để không rơi giữa trời. */
	private static void traNguoiXem(MoRaid.Tran t) {
		for (UUID u : t.doi()) {
			if (!(t.w().getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p) || !p.isAlive() || HoSo.docSo(p, KHOA_XEM) == 0) continue;
			if (p.level() == t.w() && p.isSpectator() && t.san() != null && t.san().xong()) veBe(p, t);
			tra(p);
		}
	}

	private static void tra(ServerPlayer p) {
		long luu = HoSo.docSo(p, KHOA_XEM);
		if (luu <= 0) return;
		if (p.isSpectator()) p.setGameMode(GameType.byId((int) luu - 1));
		HoSo.ghiSo(p, KHOA_XEM, 0);
		CHO_TRA.remove(p.getUUID());
	}

	/**
	 * Vắng mặt lúc trận xong (thoát game, đang ở màn hình chết, server sập) thì trả ở đây. Còn ở chiều sân thì đợi gói đưa người về làm trước
	 * cho khỏi rơi; quá 10 giây vẫn chưa ai đưa đi thì cứ trả.
	 */
	private static void traSauTran(ServerPlayer p) {
		if (!p.isAlive() || HoSo.docSo(p, KHOA_XEM) == 0 || MoRaid.cua.apply(p.getUUID()) != null) return;
		if (p.level().dimension() == CHIEU && CHO_TRA.merge(p.getUUID(), 1, Integer::sum) < 10) return;
		tra(p);
	}
}
