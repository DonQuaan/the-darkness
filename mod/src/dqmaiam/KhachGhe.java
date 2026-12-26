package dqmaiam;

import dqchung.CongTac;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Khách lạ và lời của họ. Ai đang ghé lò nào chỉ nằm trong RAM: tắt server là khách đã đi.
 * Số chuyện đã nghe ở Lo.khach (từ 3 thì Vat bày kỷ vật theo MonKhoe.KY_VAT), mốc khách sau (phút có người chơi) ở Lo.khachSau.
 */
final class KhachGhe {
	/** nhom = nhóm tiện nghi phải có từ hai loại; model, da = da có sẵn của game; chuyen = ba chuyện nối nhau, mỗi câu một phần tử. */
	record Khach(String ma, String ten, String nhom, String model, String da, String[][] chuyen) {}

	private static final Logger LOG = LoggerFactory.getLogger("dqmaiam");
	private static final int GAN = 32, VANG_GIAY = 60, THU_LAI_GIAY = 60, LAN_TIM = 24, XA_MIN = 2, XA_MAX = 5;

	static final List<Khach> DS = List.of(
		new Khach("ong_do", "Ông đồ lỡ đường", "sach", "wide", "noor", new String[][] {
			{"Thưa chủ nhà, lão xin ghé nhờ chút lửa. Trời tối nhanh quá, mà chân lão thì chậm.",
				"Thấy trong nhà có sách, lão yên bụng ngay: nhà có sách thường chẳng nỡ đuổi người đọc.",
				"Tay nải lão có một quyển chép dở, chép đã bảy năm, còn thiếu đúng trang cuối."},
			{"Lại là lão đây. Quyển sách dở hôm nọ, lão vẫn chưa viết nổi trang cuối.",
				"Thầy của lão dạy viết chữ \"nhà\" phải để nét dưới cho rộng, để người về còn có chỗ ngồi.",
				"Lão viết chữ ấy cả đời, lần nào cũng hẹp mất một chút."},
			{"Chủ nhà ạ, đêm qua lão viết xong trang cuối rồi.",
				"Trang ấy chẳng có đạo lý gì cao xa, chỉ chép lại mùi củi cháy và tiếng người hỏi lão đã ăn chưa.",
				"Quyển sách này lão xin gửi lại trên giá nhà mình. Sách có chỗ đứng rồi, lão đi mới nhẹ."}}),
		new Khach("chi_bep", "Chị bếp gánh", "bep", "slim", "makena", new String[][] {
			{"Úi chà, bếp nhà này đỏ lửa dữ hen! Cho chị đặt cái gánh xuống một chút nghen.",
				"Chị gánh nồi đi bán từ hồi còn thắt hai bím tóc, đâu có bếp nào là chị không ghé ngó.",
				"Bếp mà có mùi hành phi là chủ nhà biết thương cái bụng mình đó."},
			{"Bữa nay chị kể nghe cái nồi canh đầu tiên chị bán nghen.",
				"Mặn chát luôn! Vậy mà có ông chèo đò húp sạch hai tô, còn khen ngon.",
				"Sau chị mới biết ổng nhịn đói từ sáng. Từ đó thấy ai tới trễ là chị múc đầy hơn."},
			{"Nè, chị sắp đổi đường, gánh lên xóm trên bán ít lâu.",
				"Công thức nồi canh chị không viết ra đâu, chỉ dặn một câu: nêm xong thì đợi người ta về đủ đã.",
				"Còn cái chén sứt này chị để lại. Sứt vậy chứ nó đựng được nhiều chuyện lắm à."}}),
		new Khach("anh_dan", "Anh nhạc rong", "nhac", "wide", "kai", new String[][] {
			{"Chào nha! Tui nghe tiếng nhà mình từ tít ngoài kia, tưởng có hội, ai dè chỉ có lửa nổ lách tách.",
				"Mà nghe kỹ đi: tách, tách, rồi nghỉ. Đó là nhịp ba đó, hát theo được liền.",
				"Cho tui ngồi ké một đêm, tui trả bằng một bài chưa có tên."},
			{"Bài hôm trước tui đặt được nửa cái tên rồi: \"Gì đó... bên bếp\".",
				"Đoạn giữa bị hổng. Hồi đó má tui hay ngân nga đúng khúc ấy lúc vo gạo, mà tui quên mất.",
				"Tui đi khắp nơi, ngồi nghe người ta nấu cơm, mong lượm lại được vài nốt."},
			{"Được rồi! Nghe nè: là, la, lá... Chính nó đó, khúc của má tui!",
				"Hoá ra phải ngồi đủ lâu ở một chỗ thì nó mới chịu quay về.",
				"Tui để lại cái hộp nhạc này. Ai gõ vô thì coi như nhà mình đang có người hát."}}),
		new Khach("tho_ve", "Thợ vẽ truyền thần", "tranh", "slim", "ari", new String[][] {
			{"Xin lỗi, tôi nhìn hơi lâu. Nghề vẽ chân dung, gặp ai cũng ngó đôi mắt trước.",
				"Tranh treo ở nhà này không thẳng hàng tăm tắp. Thế là tốt, người treo đã ngắm chứ không chỉ đo.",
				"Tôi ngồi đây một lát, chờ ánh lửa đổi bên."},
			{"Có lần một cụ bà nhờ tôi vẽ chồng, chỉ theo lời bà tả. Ông mất đã lâu, không còn tấm hình nào.",
				"Tôi vẽ tới tấm thứ mười một bà mới khóc. Khác mười tấm kia đúng một chỗ: cái nheo mắt bên trái.",
				"Từ đó tôi không vội vẽ. Tôi nghe trước."},
			{"Tôi vẽ xong rồi. Không phải mặt ai cả, chỉ là chỗ trống bên bếp và một tấm đệm còn lõm.",
				"Người nào ở nhà này nhìn vào cũng sẽ thấy đúng người mình đang đợi.",
				"Xin treo nó lại đây. Mang theo thì nó chẳng giống ai nữa."}}),
		new Khach("bac_vuon", "Bác làm vườn", "cay", "wide", "efe", new String[][] {
			{"Cháu cho bác ngồi nhờ cái lưng. Cúi cả ngày, giờ đứng thẳng nó lại kêu.",
				"Cây nhà cháu được đấy. Đất trong chậu còn ẩm, là biết có người nhớ tới.",
				"Bác có mấy hạt trong túi áo, mà chưa biết là hạt gì."},
			{"Mấy hạt hôm trước ấy, bác gieo thử một hạt vào cái ống tre.",
				"Mười ngày chẳng thấy gì. Bác cứ tưới. Cháu đừng bới lên xem, bới là nó giận.",
				"Sang ngày mười một, nó đội cả mảnh vỏ trên đầu mà chui ra, trông buồn cười lắm."},
			{"Nó ra hoa rồi cháu ạ. Bông bé bằng móng tay, màu như than hồng.",
				"Bác gái nhà bác ngày xưa thích đúng màu ấy. Bác ngồi nhìn nó mà quên cả ăn.",
				"Cái chậu này bác để lại cho nhà cháu. Trong đất còn một hạt nữa, cứ từ từ mà đợi."}}),
		new Khach("be_den", "Cô thả đèn", "den", "slim", "sunny", new String[][] {
			{"Chào bạn. Mình đi ngang, thấy nhà sáng ấm quá nên đứng lại lúc nào không hay.",
				"Mình làm đèn giấy để thả trên sông. Mỗi chiếc chở một điều người ta chưa kịp nói.",
				"Đêm nay mình còn thiếu lửa mồi, cho mình xin một chút nhé."},
			{"Hôm trước có một cậu bé nhờ mình viết lên đèn: \"Con cá của con, mày bơi giỏi nha\".",
				"Mình viết nắn nót y như thế, không sửa chữ nào.",
				"Đèn trôi đến khúc quanh thì quay một vòng. Cậu bảo đó là con cá trả lời, mình cũng tin."},
			{"Mình thả đèn cho bao nhiêu người, mà chưa từng thả cái nào cho mình.",
				"Tối qua ngồi đây, mình nghĩ ra điều muốn viết rồi: \"Có chỗ để quay lại, thích thật\".",
				"Chiếc đèn này mình không thả. Mình treo lại cho nhà bạn, tối thì nó thức cùng."}}),
		new Khach("ba_tham", "Bà dệt thảm", "tham", "slim", "zuri", new String[][] {
			{"Ôi chao, sàn có thảm thế này, cái chân già của bà mừng quá.",
				"Bà dệt thảm từ thuở tay còn chưa với hết khung cửi. Nhìn mép là biết thảm được trải bao lâu rồi.",
				"Cháu cứ ngồi đó, bà vừa gỡ cuộn len vừa nói chuyện."},
			{"Trong tấm thảm nào bà cũng dệt lỗi một sợi, cố ý đấy cháu ạ.",
				"Ngày trước mẹ bà bảo: tấm thảm không chỗ vụng thì người ta chẳng dám đặt chân.",
				"Nhà cũng thế. Có cái ghế lệch, cái bát sứt, người ta mới dám ở lâu."},
			{"Cuộn len đỏ này bà giữ mãi, định dệt khăn cho đứa cháu đi xa chưa về.",
				"Ngồi bên lửa nhà cháu, bà nghĩ lại: khăn thì dệt ngay, đợi nó về rồi đo cũng chưa muộn.",
				"Đầu cuộn len bà để đây. Sợi còn dài, nhà cháu cần vá gì thì cứ nghĩ tới bà."}}),
		new Khach("tho_tac", "Thợ tạc tượng", "tuong", "wide", "steve", new String[][] {
			{"Cho ngồi nhờ. Tôi ít nói, chủ nhà đừng ngại.",
				"Tôi tạc đá. Vào nhà ai cũng gõ thử một cái vào tường, quen tay rồi.",
				"Tường này nghe đặc. Ở được."},
			{"Có khối đá tôi để ngoài sân ba mùa mưa, chưa dám đụng đục.",
				"Nhìn mãi không ra bên trong là gì. Đục vội là hỏng, mà đá thì không mọc lại.",
				"Tối qua nhìn bóng người hắt lên vách, tôi thấy rồi. Là một người đang ngồi hơ tay."},
			{"Xong tượng rồi. Hai bàn tay tạc mất lâu nhất, khuỷu phải thả lỏng mới ra người đang được nghỉ.",
				"Tượng lớn, không khiêng tới đây được.",
				"Tôi để lại cái khung gỗ đã dựng thử dáng. Nhìn nó thì nhớ ngồi xuống."}}),
		new Khach("lao_cau", "Lão câu", "be", "wide", "alex", new String[][] {
			{"Hà hà, nhà có nước là tui ghé. Cá thì không chắc, chứ chuyện thì tui câu được đầy giỏ.",
				"Nãy giờ tui ngó cái chỗ nước của nhà mình. Lặng vậy là tốt, động một cái là thấy liền.",
				"Để tui hơ đôi ủng đã, nó uống nước còn dữ hơn tui."},
			{"Kể nghe: tui rượt một con cá già suốt năm mùa. Nó sứt môi, khôn như ông xã trưởng.",
				"Nó ăn mồi của tui đều như ăn cơm tháng, mà lưỡi câu thì chừa lại.",
				"Hôm cắn thiệt, tui nhìn nó, nó nhìn tui, rồi tui thả. Bắt nó rồi mai tui dậy sớm làm chi?"},
			{"Con sứt môi nay có bầy con rồi, tui đếm được bảy đứa, đứa nào cũng láu.",
				"Tui thôi câu khúc đó. Ngồi không, ngó nước, hoá ra cũng đủ một buổi.",
				"Cây cần cũ tui gác lại nhà mình. Đứa nào rảnh thì cầm, khỏi cần mồi."}}));

	/** Một lượt ghé đang diễn ra. */
	private static final class Ghe {
		final SoNha.Lo lo;
		final Khach khach;
		/** Chỗ lò lúc khách tới: lò dời đi thì khách đi. */
		final BlockPos bep, cho;
		/** Chuyện của lượt này: số lượt đã được nghe trước đó. */
		final int lan;
		int conLai, vang;
		boolean daNghe;

		Ghe(SoNha.Lo lo, Khach khach, BlockPos cho) {
			this.lo = lo;
			this.khach = khach;
			this.bep = lo.cho();
			this.cho = cho;
			this.lan = lo.khach.getOrDefault(khach.ma(), 0);
			this.conLai = CauHinh.khachOGiay;
		}
	}

	interface Dung {
		@Nullable Entity dung(ServerLevel w, SoNha.Lo l, String vai, Function<ServerLevel, Entity> tao);
	}

	interface GhiChuyen {
		void ghi(SoNha.Lo l, String ma, @Nullable ServerPlayer ai, String them);
	}

	// Cửa sang lát khác; bài thử thay được.
	static ToIntFunction<ServerPlayer> nghiLien = HoiAm::nghiLien;
	static Function<ServerPlayer, SoNha.Lo> trongNha = Bep::trongNha;
	static Dung dung = Vat::dung;
	static BiFunction<SoNha.Lo, String, Entity> cua = Vat::cua;
	static BiConsumer<SoNha.Lo, String> go = Vat::go;
	static BiFunction<Entity, String, SoNha.Lo> loCua = Vat::loCua;
	static GhiChuyen ghi = ChuyenNha::ghi;
	static BiConsumer<ServerPlayer, Component> noi = ServerPlayer::sendSystemMessage;
	/** Bài thử đặt false để tự quay đồng hồ bằng giay(). */
	static boolean tuNhip = true;
	/** Lý do lần gần nhất không dựng được khách; rỗng = lần gần nhất dựng được. */
	static String lyDo = "";

	/** id lò -> khách đang ghé. */
	private static final Map<Integer, Ghe> DANG = new LinkedHashMap<>();
	/** id lò -> số giây còn phải chờ sau một lần không dựng được. */
	private static final Map<Integer, Integer> THU_LAI = new LinkedHashMap<>();

	private KhachGhe() {}

	static void dangKy() {
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			DANG.clear();
			THU_LAI.clear();
		});
		UseEntityCallback.EVENT.register((ai, w, tay, e, hit) -> {
			if (w.isClientSide() || !(ai instanceof ServerPlayer p) || p.isSpectator() || !CongTac.bat("maiam.khach") || dangGhe(e) == null) return InteractionResult.PASS;
			// tay phụ cũng nuốt, để thẻ tên ở tay đó không đổi được tên khách
			if (tay == InteractionHand.MAIN_HAND) cham(p, e);
			return InteractionResult.SUCCESS;
		});
		// khách bất tử, nhưng người sáng tạo đánh xuyên được cờ đó
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, nguon, st) -> !(nguon.getEntity() instanceof ServerPlayer) || loCua.apply(e, Vat.KHACH) == null);
	}

	static void tick(MinecraftServer s) {
		if (tuNhip && s.getTickCount() % 20 == 0) giay(s, DqMaiAm.heSoThu);
	}

	/** Đồng hồ khách chạy thêm troi giây. */
	static void giay(MinecraftServer s, int troi) {
		if (!CongTac.bat("maiam.khach")) {
			goHet();
			goSot();
			return;
		}
		ServerLevel w = s.overworld();
		THU_LAI.replaceAll((id, con) -> con - troi);
		THU_LAI.values().removeIf(con -> con <= 0);
		for (Ghe g : List.copyOf(DANG.values())) {
			g.conLai -= troi;
			boolean coNguoi = w.players().stream().anyMatch(p -> !p.isSpectator() && p.distanceToSqr(g.lo.x + 0.5, g.lo.y, g.lo.z + 0.5) <= (double) GAN * GAN);
			g.vang = coNguoi ? 0 : g.vang + troi;
			Entity e = cua.apply(g.lo, Vat.KHACH);
			boolean mat = e == null && daNap(w, g.cho);
			if (e != null) giuCho(g, e);
			if (mat || g.conLai <= 0 || g.vang > VANG_GIAY || SoNha.so.lo.get(g.lo.id) != g.lo || !g.lo.cho().equals(g.bep)) di(g);
		}
		goSot();
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			if (DANG.size() >= CauHinh.khachToiDa) return;
			if (p.level() != w || p.isSpectator() || nghiLien.applyAsInt(p) < CauHinh.khachNghiGiay) continue;
			SoNha.Lo l = trongNha.apply(p);
			if (l != null) moi(w, l);
		}
	}

	/** Thực thể khách còn sót mà không có lượt ghé nào (sổ còn nhớ từ lần chạy trước): gỡ. */
	private static void goSot() {
		for (SoNha.Lo l : SoNha.so.lo.values()) {
			if (!DANG.containsKey(l.id) && cua.apply(l, Vat.KHACH) != null) go.accept(l, Vat.KHACH);
		}
	}

	/** Khách không đi đâu cả: bị thuyền, xe chở hay bị đẩy lệch thì cho xuống và đưa về chỗ đã chọn. */
	private static void giuCho(Ghe g, Entity e) {
		if (e.isPassenger()) e.stopRiding();
		Vec3 cho = Vec3.atBottomCenterOf(g.cho);
		if (e.position().distanceToSqr(cho) <= 0.25) return;
		e.teleportTo(cho.x, cho.y, cho.z);
		e.setDeltaMovement(Vec3.ZERO);
	}

	private static void di(Ghe g) {
		DANG.remove(g.lo.id);
		go.accept(g.lo, Vat.KHACH);
	}

	/** Cho mọi khách đi. */
	static void goHet() {
		for (Ghe g : List.copyOf(DANG.values())) di(g);
		THU_LAI.clear();
	}

	/** Mã khách đang ghé lò này, null nếu không có. */
	static @Nullable String dangO(SoNha.Lo l) {
		Ghe g = DANG.get(l.id);
		return g == null ? null : g.khach.ma();
	}

	/** Khách hợp nhà này có số lượt được nghe ít nhất; bằng nhau thì bốc ngẫu nhiên. */
	private static @Nullable Khach chon(SoNha.Lo l, RandomSource r) {
		if (l.do_ == null) return null;
		List<Khach> it = new ArrayList<>();
		int min = Integer.MAX_VALUE;
		for (Khach k : DS) {
			if (l.do_.nhom.getOrDefault(k.nhom(), List.of()).size() < 2) continue;
			int lan = l.khach.getOrDefault(k.ma(), 0);
			if (lan < min) {
				min = lan;
				it.clear();
			}
			if (lan == min) it.add(k);
		}
		return it.isEmpty() ? null : it.get(r.nextInt(it.size()));
	}

	private static void moi(ServerLevel w, SoNha.Lo l) {
		if (DANG.containsKey(l.id) || THU_LAI.containsKey(l.id) || SoNha.so.phut < l.khachSau) return;
		Khach k = chon(l, w.getRandom());
		if (k == null) return;
		BlockPos cho = choDung(w, l.cho());
		if (cho == null) {
			thoi(l, "khong tim duoc cho dung sau " + LAN_TIM + " lan thu");
			return;
		}
		if (dung.dung(w, l, Vat.KHACH, v -> hinh(v, k, cho, l.cho())) == null) {
			thoi(l, "khong dung duoc thuc the (hinh " + CauHinh.khachHinh + ", cho dung da nap: " + daNap(w, cho) + ", cho lo da nap: " + daNap(w, l.cho()) + ")");
			return;
		}
		lyDo = "";
		DANG.put(l.id, new Ghe(l, k, cho));
		l.khachSau = SoNha.so.phut + CauHinh.khachCachPhut;
		ghi.ghi(l, "la", null, k.ma());
	}

	/** Bỏ lượt này, THU_LAI_GIAY giây sau thử lại (nên mỗi lò chỉ ghi log một lần trong khoảng đó). */
	private static void thoi(SoNha.Lo l, String vi) {
		THU_LAI.put(l.id, THU_LAI_GIAY);
		lyDo = vi;
		LOG.warn("[MaiAm] khong dung duoc khach o lo #{}: {}", l.id, vi);
	}

	/** Chỗ đứng cách bếp 2-5 khối: sàn chắc, hai ô trống, không nước không lửa; thử tối đa 24 lần. */
	private static @Nullable BlockPos choDung(ServerLevel w, BlockPos bep) {
		RandomSource r = w.getRandom();
		for (int n = 0; n < LAN_TIM; n++) {
			int dx = r.nextInt(2 * XA_MAX + 1) - XA_MAX, dz = r.nextInt(2 * XA_MAX + 1) - XA_MAX, xa = dx * dx + dz * dz;
			if (xa < XA_MIN * XA_MIN || xa > XA_MAX * XA_MAX) continue;
			int x = bep.getX() + dx, z = bep.getZ() + dz;
			if (w.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
			for (int dy : new int[] {0, -1, 1}) {
				BlockPos p = new BlockPos(x, bep.getY() + dy, z);
				BlockState san = w.getBlockState(p.below());
				if (san.isFaceSturdy(w, p.below(), Direction.UP) && !san.is(Blocks.MAGMA_BLOCK) && trong(w, p) && trong(w, p.above())) return p;
			}
		}
		return null;
	}

	private static boolean trong(ServerLevel w, BlockPos p) {
		BlockState o = w.getBlockState(p);
		return o.getCollisionShape(w, p).isEmpty() && o.getFluidState().isEmpty() && !o.is(BlockTags.FIRE);
	}

	private static boolean daNap(ServerLevel w, BlockPos p) {
		return w.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) != null && w.areEntitiesLoaded(ChunkPos.pack(p)) && w.isPositionEntityTicking(p);
	}

	/** Thực thể của khách, chưa thêm vào thế giới: hình người của game, hoặc ô bấm kèm tên nổi khi khachHinh = "chu". */
	private static @Nullable Entity hinh(ServerLevel w, Khach k, BlockPos cho, BlockPos bep) {
		CompoundTag t = new CompoundTag();
		boolean chu = CauHinh.khachHinh.equals("chu");
		if (chu) {
			t.putFloat("width", 0.9f);
			t.putFloat("height", 1.9f);
			t.putBoolean("response", true);
		} else {
			CompoundTag da = new CompoundTag();
			da.putString("texture", "minecraft:entity/player/" + k.model() + "/" + k.da());
			da.putString("model", k.model());
			t.put("profile", da);
			t.putBoolean("immovable", true);
			t.putBoolean("hide_description", true);
		}
		Entity e = chu ? EntityTypes.INTERACTION.create(w, EntitySpawnReason.COMMAND) : EntityTypes.MANNEQUIN.create(w, EntitySpawnReason.COMMAND);
		if (e == null) return null;
		// load đặt lại mọi thứ theo thẻ, nên phải đứng trước các hàm đặt bên dưới
		e.load(TagValueInput.create(ProblemReporter.DISCARDING, w.registryAccess(), t));
		e.setPermanentlyInvulnerable(true);
		e.setSilent(true);
		e.setNoGravity(true);
		e.setCustomName(Component.literal(k.ten()));
		e.setCustomNameVisible(true);
		float huong = (float) Math.toDegrees(Math.atan2(-(bep.getX() - cho.getX()), bep.getZ() - cho.getZ()));
		e.snapTo(cho.getX() + 0.5, cho.getY(), cho.getZ() + 0.5, huong, 0);
		if (e instanceof LivingEntity s) {
			s.setYHeadRot(huong);
			s.setYBodyRot(huong);
		}
		return e;
	}

	/** Lượt ghé mà thực thể e là khách; null nếu e không phải khách. */
	private static @Nullable Ghe dangGhe(Entity e) {
		SoNha.Lo l = loCua.apply(e, Vat.KHACH);
		return l == null ? null : DANG.get(l.id);
	}

	/** Nghe chuyện của lượt ghé này; người đầu tiên nghe thì lượt mới được tính. */
	static boolean cham(ServerPlayer p, Entity e) {
		if (!CongTac.bat("maiam.khach")) return false;
		Ghe g = dangGhe(e);
		if (g == null) return false;
		if (!g.daNghe) {
			g.daNghe = true;
			g.lo.khach.merge(g.khach.ma(), 1, Integer::sum);
		}
		noi(p, g.khach.ten() + ":");
		String[][] chuyen = g.khach.chuyen();
		for (String cau : chuyen[g.lan % chuyen.length]) noi(p, cau);
		return true;
	}

	private static void noi(ServerPlayer p, String cau) {
		noi.accept(p, Component.literal(cau).withStyle(x -> x.withInsertion("qt:hien")));
	}
}
