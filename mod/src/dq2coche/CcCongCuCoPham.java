package dq2coche;

import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhoiTam;
import dq2nen.KhungCoChe;
import dq2nen.Mon2;
import dq2nen.mixin.ItemEntity2Accessor;
import dqchung.Guc;
import dqchung.Khoi;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Công cụ có phẩm: cuốc, rìu, xẻng, cần câu đếm sản lượng thật trên chính món đó; phẩm II và III mở thao tác mới. */
public final class CcCongCuCoPham implements CoChe {
	private static final String KHOA = "dq2_san";

	static String loai(String ma) {
		return ma.endsWith("_pickaxe") ? "cuoc" : ma.endsWith("_axe") ? "riu" : ma.endsWith("_shovel") ? "xeng" : ma.equals("minecraft:fishing_rod") ? "cau" : "";
	}

	/** Phẩm 1 tới 3 theo sản lượng đã ghi. */
	static int pham(long san, int moc2, int moc3) {
		return san >= moc3 ? 3 : san >= moc2 ? 2 : 1;
	}

	static boolean laQuang(String ma) {
		return ma.endsWith("_ore") || ma.equals("minecraft:ancient_debris");
	}

	/** Lời chỉ đường tới mạch quặng cách người (dx, dy, dz) khối. Đông là +x, nam là +z. */
	static String huong(int dx, int dy, int dz) {
		if (dx == 0 && dz == 0) return dy > 0 ? "thẳng phía trên" : dy < 0 ? "thẳng phía dưới" : "ngay chỗ bạn đứng";
		String ngang = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? "hướng đông" : "hướng tây") : (dz > 0 ? "hướng nam" : "hướng bắc");
		return ngang + (dy > 0 ? ", cao hơn " + dy + " khối" : dy < 0 ? ", thấp hơn " + -dy + " khối" : ", ngang tầm");
	}

	/** Đồ không có độ bền, hoặc còn hơn một điểm: thao tác phá thêm không được làm gãy đồ. */
	static boolean conBen(int toiDa, int hong) {
		return toiDa <= 0 || toiDa - hong > 1;
	}

	private static String loai(ItemStack s) {
		return s.isEmpty() ? "" : loai(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
	}

	private static long san(ItemStack s) {
		CustomData d = s.get(DataComponents.CUSTOM_DATA);
		return d == null ? 0 : d.copyTag().getLongOr(KHOA, 0);
	}

	private static boolean tinh(String l, BlockState cu) {
		return switch (l) {
			case "cuoc" -> cu.is(BlockTags.MINEABLE_WITH_PICKAXE);
			case "riu" -> cu.is(BlockTags.LOGS);
			case "xeng" -> cu.is(BlockTags.MINEABLE_WITH_SHOVEL);
			default -> false;
		};
	}

	private static int moc(KhungCoChe k, String l, int bac) {
		return l.equals("cau") ? k.nguyen("cau" + bac, bac == 2 ? 20 : 80) : k.nguyen("moc" + bac, bac == 2 ? 200 : 800);
	}

	private static int pham(KhungCoChe k, ItemStack s, String l) {
		return pham(san(s), moc(k, l, 2), moc(k, l, 3));
	}

	/** Ghi thêm sản lượng lên món, trong trần mỗi giờ chơi; lên phẩm thì báo. */
	private static void ghi(KhungCoChe k, ServerPlayer p, ItemStack s, String l, int them) {
		int duoc = k.tranGio(p, l.equals("cau") ? "cau" : "khoi", them, k.nguyen(l.equals("cau") ? "tran_cau" : "tran_khoi", l.equals("cau") ? 30 : 600));
		if (duoc <= 0) return;
		int truoc = pham(k, s, l);
		long moi = san(s) + duoc;
		CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putLong(KHOA, moi));
		if (pham(k, s, l) > truoc) Chu.chat(p, Mon2.ten(s) + " lên phẩm " + pham(k, s, l) + ": " + moTa(l, pham(k, s, l)), ChatFormatting.GOLD);
	}

	static String moTa(String l, int pham) {
		if (pham < 2) return "chưa có thao tác";
		if (l.equals("cau")) return pham == 2 ? "câu được cá thì may mắn hơn trong 30 giây" : "câu được cá thì may mắn gấp đôi trong 30 giây";
		String gom = "đồ đào ra tự về túi";
		return pham == 2 ? gom : gom + switch (l) {
			case "cuoc" -> "; ngồi bấm chuột phải để dò mạch quặng";
			case "riu" -> "; ngồi chặt thì hạ luôn cả đoạn thân phía trên";
			default -> "; ngồi xúc thì lấy luôn một vạt 3x3 cùng loại";
		};
	}

	@Override
	public void mo(KhungCoChe k) {
		k.phaKhoi((p, o, cu) -> {
			ItemStack s = p.getMainHandItem();
			String l = loai(s);
			if (p.isCreative() || !tinh(l, cu)) return;
			ghi(k, p, s, l, 1);
			int pham = pham(k, s, l);
			if (pham >= 2) gom(k, p, o);
			if (pham >= 3 && p.isShiftKeyDown() && !l.equals("cuoc")) daoThem(k, p, o, cu, l);
		});
		k.moiNguoi(40, p -> {
			long nay = p.getStats().getValue(Stats.CUSTOM.get(Stats.FISH_CAUGHT));
			long[] cu = k.nho(p, "ca", () -> new long[] {nay});
			ItemStack s = loai(p.getMainHandItem()).equals("cau") ? p.getMainHandItem() : p.getOffhandItem();
			if (nay > cu[0] && loai(s).equals("cau")) {
				ghi(k, p, s, "cau", (int) Math.min(5, nay - cu[0]));
				int pham = pham(k, s, "cau");
				if (pham >= 2) p.addEffect(new MobEffectInstance(MobEffects.LUCK, 600, pham - 2));
			}
			cu[0] = nay;
		});
		k.dungMon((p, tay, mon) -> {
			if (tay != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || Guc.dangGuc(p) || !loai(mon).equals("cuoc") || pham(k, mon, "cuoc") < 3)
				return InteractionResult.PASS;
			if (!k.hoi(p, "do", k.nguyen("hoi_do", 200))) {
				Chu.nhanh(p, "Dò mạch: đợi " + (k.conHoi(p, "do") + 19) / 20 + " giây nữa.", ChatFormatting.GRAY);
				return InteractionResult.PASS;
			}
			doMach(k, p);
			return InteractionResult.SUCCESS;
		});
		k.trang("minecraft:iron_pickaxe", (p, man) -> {
			ItemStack s = p.getMainHandItem();
			String l = loai(s);
			man.them(Khoi.dong("Cuốc, rìu, xẻng, cần câu lên phẩm khi làm ra sản lượng thật. Số được ghi trên chính món đó."));
			if (l.isEmpty()) {
				man.them(Khoi.dong("Cầm một món trong bốn loại ấy rồi mở lại trang.").mau("gray"));
				return;
			}
			int pham = pham(k, s, l);
			man.them(Khoi.dong(Mon2.ten(s) + ": phẩm " + pham + ", " + moTa(l, pham) + ".").mau("gold"));
			if (pham < 3) man.them(Khoi.thanh(san(s) + "/" + moc(k, l, pham + 1) + " tới phẩm " + (pham + 1) + ": " + moTa(l, pham + 1), san(s) / (double) moc(k, l, pham + 1)));
		}, (p, nut) -> k.moTrang(p));
	}

	/** Đồ vừa văng ra quanh khối o bay về túi; túi đầy thì nằm lại như thường. */
	private static void gom(KhungCoChe k, ServerPlayer p, BlockPos o) {
		var w = p.level();
		BlockPos cho = o.immutable();
		k.sau(2, () -> {
			if (p.isRemoved() || !p.isAlive() || p.level() != w || p.blockPosition().distSqr(cho) > 100) return;
			// đồ có người ném ra hay rơi từ người chết thì để nguyên, chỉ lấy đồ vừa rơi từ khối
			for (ItemEntity it : w.getEntitiesOfClass(ItemEntity.class, new AABB(cho).inflate(0.6),
					e -> vuaRoi(e.tickCount, e.getOwner() != null, ((ItemEntity2Accessor) e).dq2$choNhat())
						&& w.players().stream().noneMatch(q -> q.isDeadOrDying() && sanXac(e.getX() - q.getX(), e.getY() - q.getY(), e.getZ() - q.getZ())))) {
				it.setNoPickUpDelay();
				it.playerTouch(p);
			}
		});
	}

	/**
	 * Món vừa do khối nhả ra: mới sinh, không ai ném, chờ nhặt không quá 10 tick (đồ người chơi ném hay rơi khi chết chờ 40). Tính theo tick của chính
	 * thực thể chứ không theo tuổi: chồng cũ gộp với món mới thì tuổi trẻ lại.
	 */
	static boolean vuaRoi(int tick, boolean coNguoiNem, int choNhat) {
		return tick <= 3 && !coNguoiNem && choNhat <= 10;
	}

	/** Mod ba lô thả ba lô ngay chỗ người chết mà chỉ đặt chờ 10 tick: món nằm sát xác thì để yên (cùng khoảng cách với dòng Hút Đồ). */
	static boolean sanXac(double dx, double dy, double dz) {
		return Math.abs(dx) <= 0.6 && Math.abs(dz) <= 0.6 && Math.abs(dy) <= 1.5;
	}

	/** Phá thêm khối cùng loại bằng đúng đường người chơi tự phá (hao độ bền, tôn trọng khu bảo vệ); không tự gọi lại chính nó. */
	private static void daoThem(KhungCoChe k, ServerPlayer p, BlockPos o, BlockState cu, String l) {
		boolean[] dang = k.nho(p, "dang_dao", () -> new boolean[1]);
		if (dang[0]) return;
		Iterable<BlockPos> ds = l.equals("riu") ? BlockPos.betweenClosed(o.above(1), o.above(k.nguyen("than", 5))) : BlockPos.betweenClosed(o.offset(-1, 0, -1), o.offset(1, 0, 1));
		var w = p.level();
		dang[0] = true;
		try {
			for (BlockPos q : ds) {
				ItemStack tay = p.getMainHandItem();
				if (!loai(tay).equals(l) || !conBen(tay.getMaxDamage(), tay.getDamageValue())) break;
				BlockState b = w.getBlockState(q);
				// khối có ruột (cát, sỏi khả nghi) phải tự tay đào, phá theo vạt là mất đồ bên trong
				if (b.is(cu.getBlock()) && !b.hasBlockEntity() && w.mayInteract(p, q) && !KhoiTam.la(w, q)) p.gameMode.destroyBlock(q.immutable());
				else if (l.equals("riu")) break; // thân cây đứt đoạn thì thôi, không với lên khúc gỗ khác phía trên
			}
		} finally {
			dang[0] = false;
		}
	}

	private static void doMach(KhungCoChe k, ServerPlayer p) {
		BlockPos o = p.blockPosition(), gan = null;
		int r = Math.min(8, k.nguyen("tam_do", 8));
		String ten = "";
		for (BlockPos q : BlockPos.betweenClosed(o.offset(-r, -r, -r), o.offset(r, r, r))) {
			BlockState s = p.level().getBlockState(q);
			if (!laQuang(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString()) || gan != null && q.distSqr(o) >= gan.distSqr(o)) continue;
			gan = q.immutable();
			ten = s.getBlock().getName().getString();
		}
		k.nhanh(p, gan == null ? "Dò mạch: trong " + r + " khối quanh đây không có quặng."
			: "Dò mạch: " + ten + " cách " + (int) Math.sqrt(gan.distSqr(o)) + " khối, " + huong(gan.getX() - o.getX(), gan.getY() - o.getY(), gan.getZ() - o.getZ()) + ".", ChatFormatting.AQUA);
	}
}
