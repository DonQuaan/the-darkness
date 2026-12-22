package dqthu;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundAddEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Mod chỉ dùng trên server thử: lệnh console /dq-tukiem-phep đánh, bắn, bay thật bằng một người chơi giả rồi đo máu, hiệu ứng, thuộc tính. */
public final class KiemPhep implements DedicatedServerModInitializer {
	private static final Logger LOG = LoggerFactory.getLogger("KiemPhep");
	private static final BlockPos CHO = new BlockPos(200, 240, 200);
	private static final Object KHOA = new Object();
	private static volatile long tick;
	private static volatile Runnable moiTick;
	private static volatile boolean soi;
	private static final java.util.concurrent.atomic.AtomicInteger TIA_SET = new java.util.concurrent.atomic.AtomicInteger(); // số tia sét Lôi Ấn đã trúng

	private java.util.regex.Pattern loc;
	private MinecraftServer s;
	private ServerLevel w;
	private Nguoi p;
	private int dat;
	private int hong;
	private final Map<String, String> bangSatThuong = new LinkedHashMap<>();

	@Override
	public void onInitializeServer() {
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((e, n, g, m, c) -> {
			if (n.typeHolder().getRegisteredName().equals("dq:set")) TIA_SET.incrementAndGet();
			if (soi) LOG.info("  sat thuong {} vao {}: goc {} thuc {} | {}", n.getMsgId() + "/" + n.typeHolder().getRegisteredName(), e.getType().toShortString(), g, m,
				StackWalker.getInstance().walk(z -> z.skip(4).limit(14).map(f -> f.getClassName().replaceAll(".*\\.", "") + "." + f.getMethodName()).toList()));
		});
		ServerTickEvents.END_SERVER_TICK.register(sv -> {
			Runnable r = moiTick;
			if (r != null) r.run();
			synchronized (KHOA) {
				tick++;
				KHOA.notifyAll();
			}
		});
		CommandRegistrationCallback.EVENT.register((d, c, e) -> d.register(Commands.literal("dq-tukiem-phep")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS))
			.executes(x -> bat(x.getSource(), "")).then(Commands.argument("loc", net.minecraft.commands.arguments.StringArgument.greedyString()).executes(x -> bat(x.getSource(), net.minecraft.commands.arguments.StringArgument.getString(x, "loc"))))));
	}

	private static int bat(net.minecraft.commands.CommandSourceStack x, String loc) {
				if (x.getEntity() != null) return 0;
				KiemPhep k = new KiemPhep();
				k.loc = java.util.regex.Pattern.compile(loc);
				k.s = x.getServer();
				Thread t = new Thread(k::chay, "KiemPhep");
				t.setDaemon(true);
				t.start();
				x.sendSuccess(() -> Component.literal("dang kiem, xem log [KiemPhep]"), false);
				return 1;
	}

	// ---------- khung ----------
	interface Bai {
		void chay() throws Exception;
	}

	private <T> T lam(Callable<T> c) {
		try {
			return s.submit(() -> {
				try {
					return c.call();
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			}).get();
		} catch (InterruptedException | ExecutionException e) {
			throw new RuntimeException(e);
		}
	}

	private void lam(Runnable r) {
		lam(() -> {
			r.run();
			return null;
		});
	}

	private void cho(int n) {
		synchronized (KHOA) {
			long den = tick + n;
			while (tick < den) {
				try {
					KHOA.wait();
				} catch (InterruptedException e) {
					throw new RuntimeException(e);
				}
			}
		}
	}

	private void lenh(String l) {
		lam(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), l));
	}

	private void bai(String ten, Bai b) {
		if (!loc.matcher(ten).find()) return;
		LOG.info("== {}", ten);
		try {
			don();
			b.chay();
		} catch (Throwable e) {
			hong++;
			LOG.error("HONG {}: nem loi", ten, e);
		}
	}

	private void kiem(String ten, boolean ok, String so, Object... a) {
		if (ok) dat++;
		else hong++;
		LOG.info("{} {}: {}", ok ? "DAT " : "HONG", ten, String.format(Locale.ROOT, so, a));
	}

	private static boolean gan(double a, double b, double sai) {
		return Math.abs(a - b) <= sai;
	}

	/** Người chơi giả nằm trong thế giới, có tick như người thật, ghi lại gói đẩy vận tốc gửi cho client. */
	private static final class Nguoi extends ServerPlayer {
		final List<Vec3> day = new ArrayList<>();

		Nguoi(ServerLevel w) {
			this(w, "KiemPhep");
		}

		Nguoi(ServerLevel w, String ten) {
			super(w.getServer(), w, new GameProfile(UUID.randomUUID(), ten), ClientInformation.createDefault());
			net.minecraft.network.Connection c = new net.minecraft.network.Connection(PacketFlow.SERVERBOUND);
			connection = new ServerGamePacketListenerImpl(w.getServer(), c, this, CommonListenerCookie.createInitial(getGameProfile(), false)) {
				@Override
				public void send(Packet<?> g, io.netty.channel.ChannelFutureListener l) {
					if (g instanceof ClientboundAddEntityMotionPacket m && m.id() == getId()) day.add(m.impulse());
				}

				@Override
				public void send(Packet<?> g) {
					send(g, null);
				}
			};
		}

		@Override
		public void tick() {
			super.tick();
			doTick();
		}

		@Override
		public ItemStack getProjectile(ItemStack vk) { // không qua túi tên của mod khác: người giả chưa có hồ sơ ở đó
			return ItemStack.EMPTY;
		}

		void danh(Entity e) {
			attackStrengthTicker = 1000;
			attack(e);
		}
	}

	private void ve() { // về giữa sàn
		p.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 0.5, 0, 0);
		p.setOnGround(true);
		p.fallDistance = 0;
		p.setShiftKeyDown(false);
		p.setLastClientInput(Input.EMPTY);
		p.setKnownMovement(Vec3.ZERO);
		p.setDeltaMovement(Vec3.ZERO);
	}

	private void don() {
		lam(() -> {
			w.getEntities((Entity) null, new AABB(CHO).inflate(40, 120, 40), e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard);
			p.stopRiding();
			p.stopFallFlying();
			ve();
			for (EquipmentSlot o : EquipmentSlot.VALUES) p.setItemSlot(o, ItemStack.EMPTY);
			p.getInventory().clearContent();
			p.removeAllEffects();
			p.setHealth(p.getMaxHealth());
			p.getFoodData().setFoodLevel(10); // dưới 18: không tự hồi máu
			p.setAbsorptionAmount(0);
			p.day.clear();
		});
		lenh("scoreboard players reset " + p.getScoreboardName());
		cho(3);
	}

	private Holder<Enchantment> ma(String id) {
		Registry<Enchantment> r = w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		return r.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, id.contains(":") ? Identifier.parse(id) : Identifier.fromNamespaceAndPath("dq", id)));
	}

	private ItemStack do_(Item i, Object... phep) {
		ItemStack x = new ItemStack(i);
		for (int k = 0; k < phep.length; k += 2) x.enchant(ma((String) phep[k]), (Integer) phep[k + 1]);
		return x;
	}

	private <T extends Mob> T quai(EntityType<T> loai, double dx, double dz, double mau) {
		return lam(() -> {
			T e = loai.create(w, EntitySpawnReason.COMMAND);
			e.snapTo(CHO.getX() + 0.5 + dx, CHO.getY() + 1, CHO.getZ() + 0.5 + dz, 0, 0);
			w.addFreshEntity(e);
			e.setPersistenceRequired();
			e.getGoalSelector().removeAllGoals(g -> true);
			((net.minecraft.world.entity.ai.goal.GoalSelector) truong(Mob.class, "targetSelector").get(e)).removeAllGoals(g -> true);
			e.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mau);
			e.getAttribute(Attributes.ARMOR).setBaseValue(0);
			e.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
			for (EquipmentSlot o : EquipmentSlot.VALUES) e.setItemSlot(o, ItemStack.EMPTY);
			e.removeAllEffects();
			e.setHealth((float) e.getMaxHealth());
			return e;
		});
	}

	private static java.lang.reflect.Field truong(Class<?> c, String ten) throws NoSuchFieldException {
		var f = c.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	private void cam(EquipmentSlot o, ItemStack x) {
		lam(() -> p.setItemSlot(o, x));
		cho(3); // chờ thuộc tính của món đồ được áp
	}

	private float mau(LivingEntity e) {
		return lam(() -> e.getHealth());
	}

	private int cap(LivingEntity e, Holder<MobEffect> h) {
		return lam(() -> e.hasEffect(h) ? e.getEffect(h).getAmplifier() : -1);
	}

	/** Sát thương trung bình mỗi đòn chém thật (đủ lực), cách nhau đúng nhịp của vũ khí. */
	private double chem(ItemStack vk, LivingEntity t, int n, int nhip, Runnable truoc) {
		cam(EquipmentSlot.MAINHAND, vk);
		cho(12); // hết thời gian miễn đòn của lần đo trước
		double tong = 0;
		for (int i = 0; i < n; i++) {
			tong += lam(() -> {
				if (truoc != null) truoc.run();
				t.setHealth(t.getMaxHealth());
				float a = t.getHealth();
				p.danh(t);
				return a - t.getHealth();
			});
			cho(nhip);
		}
		return tong / n;
	}

	private void ban(ItemStack vk, Vec3 dich) {
		Vec3 h = dich.subtract(p.getX(), p.getEyeY() - 0.1, p.getZ());
		ItemStack dan = new ItemStack(Items.ARROW);
		AbstractArrow a = ((ArrowItem) Items.ARROW).createArrow(w, dan, p, vk);
		a.pickup = AbstractArrow.Pickup.DISALLOWED;
		Projectile.spawnProjectileUsingShoot(a, w, dan, h.x, h.y, h.z, 3, 0);
	}

	private double banNhieu(ItemStack vk, LivingEntity t, int n, int nhip) {
		cam(EquipmentSlot.MAINHAND, vk);
		double tong = 0;
		for (int i = 0; i < n; i++) {
			lam(() -> {
				t.setHealth(t.getMaxHealth());
				ban(vk, t.position().add(0, 1.2, 0));
			});
			cho(nhip);
			tong += lam(() -> t.getMaxHealth() - t.getHealth());
		}
		return tong / n;
	}

	private void ngang(String ma, String vk, double goc, double sharp, double co) {
		double them = co - goc;
		bangSatThuong.put(ma, String.format(Locale.ROOT, "%s: tay khong phep %.2f, Sharpness V %.2f, co phep %.2f (them %.2f/don)", vk, goc, sharp, co, them));
		kiem(ma + " khong vuot tran can bang", co <= sharp * 1.35 && them <= 3 * 1.35 + 0.3, "%.2f so voi tran %.2f (Sharpness V %.2f + 35 %%)", co, sharp * 1.35, sharp);
	}

	// ---------- chạy ----------
	private void chay() {
		try {
			w = s.overworld();
			lenh("tick rate 100");
			lenh("gamerule spawn_mobs false");
			lenh("gamerule advance_time false");
			lenh("gamerule advance_weather false");
			lenh("time set 6000");
			lenh("weather clear");
			lam(() -> {
				for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) w.setChunkForced((CHO.getX() >> 4) + cx, (CHO.getZ() >> 4) + cz, true);
			});
			for (int i = 0; i < 6000 && !lam(() -> w.isPositionEntityTicking(CHO.offset(20, 0, 20)) && w.isPositionEntityTicking(CHO.offset(-20, 0, -20))); i++) cho(5);
			lam(() -> {
				for (BlockPos b : BlockPos.betweenClosed(CHO.offset(-14, 0, -14), CHO.offset(14, 0, 14))) w.setBlock(b, Blocks.GLOWSTONE.defaultBlockState(), 2);
				p = new Nguoi(w);
				p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
				ve();
				w.addNewPlayer(p);
			});
			cho(5);
			bai("dang ky, am thanh, the", this::dangKy);
			bai("loot sach", this::loot);
			bai("ro ri bac cao", this::roRi);
			bai("ban nua dem", this::banNuaDem);
			bai("de va loai do", this::de);
			bai("ban phu phep", this::banPhuPhep);
			bai("thu thu", this::thuThu);
			bai("vet_trang", this::vetTrang);
			bai("xe_giap", this::xeGiap);
			bai("dau_san", this::dauSan);
			bai("hai_luu, xuyen_van", this::nuocVaGiao);
			bai("tinh_thach, nhip_mo", this::dao);
			bai("vung_chai, buoc_hoa", this::giapBac1);
			bai("canh_thep", this::canhThep);
			bai("cau_mua, toa_thien", this::mua);
			bai("huyet_khe", this::huyetKhe);
			bai("dia_chan", this::diaChan);
			bai("mua_sao", this::muaSao);
			bai("bang_lan", this::bangLan);
			bai("voi_rong, hai_than", this::dinhBa);
			bai("thien_thach", this::thienThach);
			bai("ky_si", this::kySi);
			bai("chong phep", this::chongPhep);
			bai("mien don", this::mienDon);
			bai("ten no mot lan", this::tenNoMotLan);
			bai("boss rieng", this::bossRieng);
			bai("khien_hon", this::khienHon);
			bai("tan_anh, linh_giac", this::tanAnh);
			bai("thuan_gio", this::thuanGio);
			bai("dich_anh", this::dichAnh);
			bai("loi_an", this::loiAn);
			bai("phuong_hoang", this::phuongHoang);
			bai("niet_ban", this::nietBan);
			bai("cuoi_gio", this::cuoiGio);
			bai("dap_van", this::dapVan);
			bai("hieu nang", this::hieuNang);
			bangSatThuong.forEach((k, v) -> LOG.info("BANG {} | {}", k, v));
		} catch (Throwable e) {
			hong++;
			LOG.error("HONG: ngung giua chung", e);
		} finally {
			lam(() -> {
				moiTick = null;
				if (p != null) p.discard();
			});
			lenh("tick rate 20");
			LOG.info("XONG: {} dat, {} HONG", dat, hong);
		}
	}

	private static final String[] BAC1 = {"vet_trang", "xe_giap", "dau_san", "hai_luu", "xuyen_van", "tinh_thach", "nhip_mo", "vung_chai", "buoc_hoa", "canh_thep", "cau_mua", "toa_thien"};
	private static final String[] BAC2 = {"huyet_khe", "dia_chan", "mua_sao", "bang_lan", "voi_rong", "thien_thach", "ky_si", "khien_hon", "tan_anh", "linh_giac", "thuan_gio"};
	private static final String[] BAC3 = {"dich_anh", "loi_an", "phuong_hoang", "hai_than", "niet_ban", "cuoi_gio", "dap_van"};

	private void dangKy() {
		lam(() -> {
			var r = w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
			long n = r.keySet().stream().filter(k -> k.getNamespace().equals("dq")).count();
			kiem("so phu phep dq", n == 30, "%d", n);
			String[][] b = {BAC1, BAC2, BAC3};
			for (int i = 0; i < 3; i++) {
				var t = TagKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("dq", "bac" + (i + 1)));
				Set<String> co = new HashSet<>();
				r.getTagOrEmpty(t).forEach(h -> co.add(h.unwrapKey().get().identifier().getPath()));
				kiem("the dq:bac" + (i + 1), co.equals(Set.of(b[i])), "%d", co.size());
			}
			Set<String> thieu = new HashSet<>();
			var ham = s.getFunctions();
			int soHam = 0;
			for (Identifier id : ham.getFunctionNames()) if (id.getNamespace().equals("dq") && id.getPath().startsWith("phep/")) soHam++;
			kiem("ham dq:phep nap duoc", soHam == Du.HAM, "%d", soHam);
			for (String a : AM.split(" ")) if (!BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.parse(a))) thieu.add(a);
			kiem("am thanh co that", thieu.isEmpty(), "thieu %s", thieu);
			int nMod = 0;
			for (Holder<EntityType<?>> h : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("dq", "phep/muc_tieu"))))
				if (!h.unwrapKey().get().identifier().getNamespace().equals("minecraft")) nMod++;
			kiem("the quai cua mod nhan ra", nMod >= 30, "%d loai quai mod", nMod);
			var ten = Enchantment.getFullname(ma("vet_trang"), 3);
			LOG.info("ten hien khi khong co goi ngon ngu: {} | mau {}", ten.getString(), ten.getStyle().getColor());
		});
	}

	private static final String AM = Du.AM;

	private List<ItemStack> quay(String bang) {
		var key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("dq", bang));
		return s.reloadableRegistries().getLootTable(key).getRandomItems(new LootParams.Builder(w).create(LootContextParamSets.EMPTY));
	}

	private void loot() {
		String[][] b = {BAC1, BAC2, BAC3};
		lam(() -> {
			for (int i = 0; i < 3; i++) {
				Map<String, Integer> dem = new HashMap<>();
				int sai = 0;
				for (int k = 0; k < 3000; k++) {
					var ra = quay("sach/bac" + (i + 1));
					var e = ra.isEmpty() ? null : ra.getFirst().get(DataComponents.STORED_ENCHANTMENTS);
					if (ra.size() != 1 || !ra.getFirst().is(Items.ENCHANTED_BOOK) || e == null || e.size() != 1) {
						sai++;
						continue;
					}
					var h = e.keySet().iterator().next();
					if (e.getLevel(h) < 1 || e.getLevel(h) > h.value().getMaxLevel()) sai++;
					dem.merge(h.unwrapKey().get().identifier().toString(), 1, Integer::sum);
				}
				Set<String> du = new HashSet<>();
				for (String x : b[i]) du.add("dq:" + x);
				kiem("loot dq:sach/bac" + (i + 1), sai == 0 && dem.keySet().equals(du), "3000 cuon, %d sai, %d loai, it nhat %d cuon/loai, do hiem %s", sai, dem.size(),
					dem.values().stream().min(Integer::compare).orElse(0), quay("sach/bac" + (i + 1)).getFirst().get(DataComponents.RARITY));
			}
		});
	}

	/** Đếm phép dq theo bậc trên một món (cả sách). */
	private static void demBac(ItemStack x, int[] dem) {
		for (var c : List.of(DataComponents.STORED_ENCHANTMENTS, DataComponents.ENCHANTMENTS)) {
			var e = x.get(c);
			if (e == null || e.isEmpty()) continue;
			dem[0]++;
			for (var h : e.keySet()) {
				var id = h.unwrapKey().get().identifier();
				if (!id.getNamespace().equals("dq")) continue;
				dem[List.of(BAC1).contains(id.getPath()) ? 1 : List.of(BAC2).contains(id.getPath()) ? 2 : 3]++;
			}
		}
	}

	/** Loot của mod khác không ghi options: bậc 1 được, bậc 2 và 3 phải bằng 0. */
	private void roRi() {
		int[] tong = new int[4];
		int[] bang = new int[2];
		List<String> lot = new ArrayList<>();
		for (String ten : Du.BANG.split(" ")) {
			int[] dem = new int[4];
			boolean ok = lam(() -> {
				var key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(ten));
				var ds = s.reloadableRegistries().getLootTable(key);
				var so = new LootParams.Builder(w).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(CHO))
					.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, p)
					.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.DAMAGE_SOURCE, w.damageSources().playerAttack(p))
					.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.LAST_DAMAGE_PLAYER, p).create(LootContextParamSets.ENTITY);
				try {
					for (int i = 0; i < 4000; i++) for (ItemStack x : ds.getRandomItems(so)) demBac(x, dem);
					return true;
				} catch (RuntimeException e) {
					LOG.info("  khong quay duoc {}: {}", ten, e.toString());
					return false;
				}
			});
			bang[ok ? 0 : 1]++;
			for (int i = 0; i < 4; i++) tong[i] += dem[i];
			if (dem[2] + dem[3] > 0) lot.add(ten + " " + java.util.Arrays.toString(dem));
			if (ten.equals("littlejoys:dig_spot/dirt") || ten.equals("mns:vaults/large_arena/main") || ten.equals("mns:chests/hanging_spire/vault"))
				LOG.info("  BANG {}: 4000 lan, {} mon co phep, dq bac 1 {}, bac 2 {}, bac 3 {}", ten, dem[0], dem[1], dem[2], dem[3]);
			cho(1);
		}
		kiem("loot mod khac khong ghi options khong ra bac 2, 3", bang[0] >= 40 && tong[1] > 0 && lot.isEmpty(), "%d bang x 4000 lan (%d bang khong quay duoc): %d mon co phep, bac 1 %d, bac 2 %d, bac 3 %d; lot %s", bang[0], bang[1], tong[0], tong[1], tong[2], tong[3], lot);
		int[] muc = new int[4];
		lam(() -> {
			RandomSource r = RandomSource.create(5);
			for (int cap = 1; cap <= 100; cap++) for (int i = 0; i < 400; i++) demBac(EnchantmentHelper.enchantItem(r, new ItemStack(Items.BOOK), cap, w.registryAccess(), java.util.Optional.empty()), muc);
		});
		kiem("enchant_with_levels muc 1-100 khong ghi options khong ra bac 2, 3", muc[1] > 0 && muc[2] == 0 && muc[3] == 0, "40000 cuon: bac 1 %d, bac 2 %d, bac 3 %d", muc[1], muc[2], muc[3]);
	}

	/** Gọi thẳng hàm liệt kê của Bàn Nửa Đêm (Arcana Novum) với sách trắng và với kiếm đã có Huyết Khế I. */
	private void banNuaDem() throws Exception {
		Class<?> c = Class.forName("net.borisshoes.arcananovum.gui.midnightenchanter.MidnightEnchanterGui");
		var un = truong(Class.forName("sun.misc.Unsafe"), "theUnsafe");
		Object gui = Class.forName("sun.misc.Unsafe").getMethod("allocateInstance", Class.class).invoke(un.get(null), c);
		Class<?> k = c;
		java.lang.reflect.Field f = null;
		while (f == null) try {
			f = truong(k, "player");
		} catch (NoSuchFieldException e) {
			k = k.getSuperclass();
		}
		f.set(gui, p);
		var ham = c.getDeclaredMethod("getEnchantsForItem", ItemStack.class);
		ham.setAccessible(true);
		StringBuilder b = new StringBuilder();
		int[][] dem = new int[2][4];
		ItemStack[] mon = {new ItemStack(Items.BOOK), do_(Items.DIAMOND_SWORD, "huyet_khe", 1)};
		List<String> cao = new ArrayList<>();
		for (int i = 0; i < 2; i++) {
			ItemStack x = mon[i];
			List<?> ds = lam(() -> (List<?>) ham.invoke(gui, x));
			for (Object o : ds) {
				var m = o.getClass().getDeclaredMethod("enchantment");
				m.setAccessible(true);
				var id = ((Holder<?>) m.invoke(o)).unwrapKey().get().identifier();
				dem[i][0]++;
				if (!id.getNamespace().equals("dq")) continue;
				int bac = List.of(BAC1).contains(id.getPath()) ? 1 : List.of(BAC2).contains(id.getPath()) ? 2 : 3;
				dem[i][bac]++;
				if (bac > 1) cao.add((i == 0 ? "sach:" : "kiem:") + id.getPath());
			}
		}
		kiem("Ban Nua Dem khong ban bac 2, 3; mon da co thi nang duoc", dem[0][0] > 50 && dem[0][1] > 12 && dem[0][2] == 0 && dem[0][3] == 0 && cao.equals(List.of("kiem:huyet_khe")), "sach trang: %d dong, bac 1 %d, bac 2 %d, bac 3 %d; bac cao con hien: %s", dem[0][0], dem[0][1], dem[0][2], dem[0][3], cao);
	}

	private ItemStack ghep(ItemStack mon, String phep, int cap) {
		AnvilMenu m = new AnvilMenu(1, p.getInventory(), ContainerLevelAccess.create(w, CHO));
		p.experienceLevel = 200;
		m.getSlot(0).set(mon);
		m.getSlot(1).set(EnchantmentHelper.createBook(new EnchantmentInstance(ma(phep), cap)));
		return m.getSlot(2).getItem().copy();
	}

	private void de() {
		Object[][] mon = {
			{"vet_trang", Items.DIAMOND_SWORD, Items.BOW}, {"xe_giap", Items.DIAMOND_AXE, Items.DIAMOND_SWORD}, {"dau_san", Items.BOW, Items.TRIDENT}, {"hai_luu", Items.TRIDENT, Items.DIAMOND_SWORD},
			{"xuyen_van", Items.DIAMOND_SPEAR, Items.DIAMOND_SWORD}, {"tinh_thach", Items.DIAMOND_PICKAXE, Items.DIAMOND_SHOVEL}, {"nhip_mo", Items.DIAMOND_PICKAXE, Items.BOW}, {"vung_chai", Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS},
			{"buoc_hoa", Items.DIAMOND_BOOTS, Items.DIAMOND_HELMET}, {"canh_thep", Items.ELYTRA, Items.DIAMOND_CHESTPLATE}, {"cau_mua", Items.FISHING_ROD, Items.BOW}, {"toa_thien", Items.DIAMOND_CHESTPLATE, Items.ELYTRA},
			{"huyet_khe", Items.DIAMOND_AXE, Items.MACE}, {"dia_chan", Items.DIAMOND_AXE, Items.DIAMOND_SWORD}, {"mua_sao", Items.BOW, Items.CROSSBOW}, {"bang_lan", Items.CROSSBOW, Items.BOW},
			{"voi_rong", Items.TRIDENT, Items.DIAMOND_SPEAR}, {"thien_thach", Items.MACE, Items.DIAMOND_AXE}, {"ky_si", Items.DIAMOND_SPEAR, Items.DIAMOND_AXE}, {"khien_hon", Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS},
			{"tan_anh", Items.DIAMOND_LEGGINGS, Items.DIAMOND_CHESTPLATE}, {"linh_giac", Items.DIAMOND_HELMET, Items.DIAMOND_BOOTS}, {"thuan_gio", Items.ELYTRA, Items.DIAMOND_CHESTPLATE},
			{"dich_anh", Items.DIAMOND_SWORD, Items.DIAMOND_AXE}, {"loi_an", Items.MACE, Items.BOW}, {"phuong_hoang", Items.CROSSBOW, Items.DIAMOND_SWORD}, {"hai_than", Items.TRIDENT, Items.DIAMOND_SWORD},
			{"niet_ban", Items.DIAMOND_CHESTPLATE, Items.ELYTRA}, {"cuoi_gio", Items.ELYTRA, Items.DIAMOND_BOOTS}, {"dap_van", Items.DIAMOND_BOOTS, Items.ELYTRA}};
		lam(() -> {
			List<String> loi = new ArrayList<>();
			for (Object[] x : mon) {
				String id = (String) x[0];
				ItemStack ra = ghep(new ItemStack((Item) x[1]), id, 1);
				ItemStack sai = ghep(new ItemStack((Item) x[2]), id, 1);
				if (EnchantmentHelper.getItemEnchantmentLevel(ma(id), ra) != 1) loi.add(id + " khong gan duoc vao " + x[1]);
				if (!sai.isEmpty()) loi.add(id + " gan nham vao " + x[2]);
			}
			kiem("30 phep: gan dung loai, bi tu choi o do sai loai", loi.isEmpty() && mon.length == 30, "%s", loi);
			loi.clear();
			Object[][] ky = {{Items.DIAMOND_SWORD, "minecraft:sharpness", "vet_trang"}, {Items.DIAMOND_PICKAXE, "minecraft:silk_touch", "tinh_thach"}, {Items.DIAMOND_SWORD, "dich_anh", "loi_an"},
				{Items.BOW, "mua_sao", "phuong_hoang"}, {Items.TRIDENT, "voi_rong", "hai_than"}, {Items.TRIDENT, "minecraft:channeling", "hai_than"}, {Items.DIAMOND_CHESTPLATE, "khien_hon", "niet_ban"},
				{Items.ELYTRA, "thuan_gio", "cuoi_gio"}, {Items.DIAMOND_SPEAR, "loi_an", "ky_si"}, {Items.DIAMOND_SWORD, "enchantmentsplus:lifesteal", "huyet_khe"}};
			for (Object[] x : ky) if (!ghep(do_((Item) x[0], x[1], 1), (String) x[2], 1).isEmpty()) loi.add(x[1] + "+" + x[2]);
			kiem("10 cap ky nhau bi de tu choi", loi.isEmpty(), "%s", loi);
			ItemStack hop = ghep(do_(Items.DIAMOND_SWORD, "minecraft:sharpness", 5, "loi_an", 1), "huyet_khe", 2);
			kiem("Sharpness V + Loi An + Huyet Khe di chung", hop.getEnchantments().size() == 3, "%s", hop.getEnchantments().keySet().stream().map(h -> h.unwrapKey().get().identifier().getPath()).toList());
		});
	}

	private void banPhuPhep() {
		lam(() -> {
			var t = w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getTagOrEmpty(TagKey.create(Registries.ENCHANTMENT, Identifier.withDefaultNamespace("in_enchanting_table")));
			List<Holder<Enchantment>> ds = new ArrayList<>();
			t.forEach(ds::add);
			Set<String> dq = new HashSet<>();
			ds.stream().map(h -> h.unwrapKey().get().identifier()).filter(i -> i.getNamespace().equals("dq")).forEach(i -> dq.add(i.getPath()));
			kiem("ban phu phep chi co bac 1", dq.equals(Set.of(BAC1)), "%d phep dq tren tong %d", dq.size(), ds.size());
			RandomSource r = RandomSource.create(7);
			StringBuilder b = new StringBuilder();
			boolean ok = true;
			for (Item i : new Item[] {Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.BOW, Items.DIAMOND_PICKAXE, Items.DIAMOND_BOOTS, Items.DIAMOND_LEGGINGS, Items.TRIDENT, Items.FISHING_ROD, Items.DIAMOND_SPEAR}) {
				int co = 0;
				for (int k = 0; k < 4000; k++) if (EnchantmentHelper.selectEnchantment(r, new ItemStack(i), 30, ds.stream()).stream().anyMatch(e -> e.enchantment().unwrapKey().get().identifier().getNamespace().equals("dq"))) co++;
				double tl = co / 40.0;
				ok &= tl > 0.2 && tl < 15;
				b.append(String.format(Locale.ROOT, "%s %.1f%%, ", BuiltInRegistries.ITEM.getKey(i).getPath(), tl));
			}
			kiem("ty le ra phep dq o bac 30", ok, "%s", b);
		});
	}

	private void thuThu() {
		lam(() -> {
			int co = 0;
			int thapNhat = 99;
			int caoNhat = 0;
			Set<String> ra = new HashSet<>();
			boolean sai = false;
			for (int i = 0; i < 400; i++) {
				Villager v = EntityTypes.VILLAGER.create(w, EntitySpawnReason.COMMAND);
				v.snapTo(CHO.getX(), CHO.getY() + 1, CHO.getZ(), 0, 0);
				v.setVillagerData(v.getVillagerData().withProfession(w.registryAccess(), VillagerProfession.LIBRARIAN).withLevel(5));
				for (var o : v.getOffers()) {
					var e = o.getResult().get(DataComponents.STORED_ENCHANTMENTS);
					if (e == null) continue;
					for (var h : e.keySet()) {
						var id = h.unwrapKey().get().identifier();
						if (!id.getNamespace().equals("dq")) continue;
						co++;
						ra.add(id.getPath());
						int gia = o.getBaseCostA().getCount();
						thapNhat = Math.min(thapNhat, gia);
						caoNhat = Math.max(caoNhat, gia);
						sai |= !List.of(BAC1).contains(id.getPath()) || !o.getBaseCostA().is(Items.EMERALD) || o.getMaxUses() != 3 || !o.getCostB().is(Items.BOOK);
					}
				}
				v.discard();
			}
			kiem("thu thu bac thay ban sach bac 1", co > 10 && !sai && thapNhat >= 40 && caoNhat <= 64, "%d/400 nguoi co ban, gia %d-%d ngoc, %d loai", co, thapNhat, caoNhat, ra.size());
		});
	}

	// ---------- bậc 1 ----------
	private void vetTrang() {
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		double goc = chem(new ItemStack(Items.DIAMOND_SWORD), t, 10, 13, null);
		double sharp = chem(do_(Items.DIAMOND_SWORD, "minecraft:sharpness", 5), t, 10, 13, null);
		double ngay = chem(do_(Items.DIAMOND_SWORD, "vet_trang", 3), t, 10, 13, null);
		lenh("time set 18000");
		cho(3);
		double dem = chem(do_(Items.DIAMOND_SWORD, "vet_trang", 3), t, 10, 13, null);
		lenh("time set 6000");
		kiem("vet_trang III: ngay khong them, dem them", gan(ngay, goc, 0.05) && gan(dem - goc, 3.6, 0.1), "khong phep %.2f, ngay %.2f, dem %.2f", goc, ngay, dem);
		ngang("vet_trang", "kiem kim cuong (dem)", goc, sharp, dem);
	}

	/** Con mới tinh cho mỗi cấu hình: đánh lâu thì giáp hiệu dụng của mục tiêu tụt dần (mod khác), đo nối tiếp sẽ lệch. */
	private double chemMoi(ItemStack vk, int giap, int n, int nhip) {
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		lam(() -> t.getAttribute(Attributes.ARMOR).setBaseValue(giap));
		double a = chem(vk, t, n, nhip, null);
		lam(() -> t.discard());
		cho(130);
		return a;
	}

	private void xeGiap() {
		var t0 = quai(EntityTypes.HUSK, 0, 2, 1000);
		lam(() -> t0.getAttribute(Attributes.ARMOR).setBaseValue(20));
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < 16; i++) {
			double a = chem(do_(Items.DIAMOND_AXE, "minecraft:sharpness", 5), t0, 1, 8, null);
			b.append(String.format(Locale.ROOT, "%.2f(%d mon, giap %.0f) ", a, lam(() -> p.getMainHandItem().getDamageValue()), lam(() -> t0.getAttributeValue(Attributes.ARMOR))));
		}
		LOG.info("chuy y do troi: 16 nhat Sharpness V lien tiep vao cung mot con: {} | hieu ung tren con do: {}", b, lam(() -> t0.getActiveEffects().toString()));
		lam(() -> t0.discard());
		double goc = chemMoi(new ItemStack(Items.DIAMOND_AXE), 20, 8, 20);
		double sharp = chemMoi(do_(Items.DIAMOND_AXE, "minecraft:sharpness", 5), 20, 8, 20);
		double co = chemMoi(do_(Items.DIAMOND_AXE, "xe_giap", 3), 20, 8, 20);
		kiem("xe_giap III xuyen giap", co > goc * 1.08, "giap 20: %.2f -> %.2f (+%.0f %%)", goc, co, (co / goc - 1) * 100);
		ngang("xe_giap", "riu kim cuong, dich 20 giap", goc, sharp, co);
	}

	private void dauSan() {
		var t = quai(EntityTypes.HUSK, 0, 6, 1000);
		double goc = banNhieu(new ItemStack(Items.BOW), t, 10, 14);
		double power = banNhieu(do_(Items.BOW, "minecraft:power", 5), t, 10, 14);
		lam(() -> t.removeAllEffects());
		double dau = banNhieu(do_(Items.BOW, "dau_san", 2), t, 1, 5);
		int sang = cap(t, MobEffects.GLOWING);
		double sau = banNhieu(do_(Items.BOW, "dau_san", 2), t, 10, 14);
		kiem("dau_san II: phat dau danh dau, phat sau dau hon", sang >= 0 && gan(dau, goc, 0.6) && sau > goc + 1.5, "khong phep %.2f, phat dau %.2f, phat sau %.2f, phat sang %s", goc, dau, sau, sang >= 0);
		ngang("dau_san", "cung (so voi Power V)", goc, power, sau);
	}

	private void nuocVaGiao() {
		cam(EquipmentSlot.MAINHAND, do_(Items.TRIDENT, "hai_luu", 1));
		cho(25);
		int kho = cap(p, MobEffects.DOLPHINS_GRACE);
		lam(() -> {
			for (int y = 1; y <= 2; y++) w.setBlock(CHO.above(y), Blocks.WATER.defaultBlockState(), 2);
		});
		cho(25);
		int uot = cap(p, MobEffects.DOLPHINS_GRACE);
		lam(() -> {
			for (int y = 1; y <= 2; y++) for (BlockPos b : BlockPos.betweenClosed(CHO.offset(-9, y, -9), CHO.offset(9, y, 9))) w.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
		});
		kiem("hai_luu: tren can khong, duoi nuoc co Dolphin's Grace", kho < 0 && uot == 0, "can %d, nuoc %d", kho, uot);
		cam(EquipmentSlot.MAINHAND, do_(Items.DIAMOND_SPEAR, "xuyen_van", 2));
		lam(() -> p.postPiercingAttack());
		kiem("xuyen_van II: dam xong co Speed II", cap(p, MobEffects.SPEED) == 1, "cap %d, %d tick", cap(p, MobEffects.SPEED), lam(() -> p.getEffect(MobEffects.SPEED).getDuration()));
	}

	private int kinhNghiem() {
		int n = 0;
		for (ExperienceOrb o : w.getEntitiesOfClass(ExperienceOrb.class, new AABB(CHO).inflate(12))) {
			int cu = p.totalExperience;
			for (int i = 0; i < 100 && !o.isRemoved(); i++) {
				p.takeXpDelay = 0;
				o.playerTouch(p);
			}
			n += p.totalExperience - cu;
		}
		return n;
	}

	/** n lần rơi kinh nghiệm qua đường của game (Block.spawnAfterBreak), rồi người chơi nhặt. */
	private int daoQuang(ItemStack cuoc, Block quang, int n) {
		cam(EquipmentSlot.MAINHAND, cuoc);
		return lam(() -> {
			// viên của lần đo trước (mod khác hoãn việc vỡ khối nên rơi trễ) không được tính vào lần này; cả vòng đo nằm trong một tick
			for (ExperienceOrb o : w.getEntitiesOfClass(ExperienceOrb.class, new AABB(CHO).inflate(40))) {
				LOG.info("  bo vien kinh nghiem cu truoc khi do {}: {} XP, tuoi {}", quang, o.getValue(), o.tickCount);
				o.discard();
			}
			int xp = 0;
			for (int i = 0; i < n; i++) {
				quang.defaultBlockState().spawnAfterBreak(w, CHO.offset(5, 2, 0), cuoc, true, p);
				xp += kinhNghiem();
			}
			return xp;
		});
	}

	private int daoThat(ItemStack cuoc, Block quang, int n) {
		cam(EquipmentSlot.MAINHAND, cuoc);
		int xp = 0;
		for (int i = 0; i < n; i++) {
			xp += lam(() -> {
				BlockPos b = CHO.offset(5, 2, 0);
				w.setBlock(b, quang.defaultBlockState(), 2);
				int cu = p.totalExperience;
				boolean vo = p.gameMode.destroyBlock(b);
				if (!vo) LOG.info("  mod khac chan dao {}", quang);
				return p.totalExperience - cu + kinhNghiem();
			});
			cho(2);
		}
		lam(() -> w.getEntities((Entity) null, new AABB(CHO).inflate(12), e -> e instanceof net.minecraft.world.entity.item.ItemEntity).forEach(Entity::discard));
		return xp;
	}

	private void dao() {
		LOG.info("dao that 40 quang lapis bang cuoc tinh_thach III: {} XP; cuoc thuong: {} XP", daoThat(do_(Items.DIAMOND_PICKAXE, "tinh_thach", 3), Blocks.LAPIS_ORE, 40), daoThat(new ItemStack(Items.DIAMOND_PICKAXE), Blocks.LAPIS_ORE, 40));
		int goc = daoQuang(new ItemStack(Items.DIAMOND_PICKAXE), Blocks.DIAMOND_ORE, 400);
		int co = daoQuang(do_(Items.DIAMOND_PICKAXE, "tinh_thach", 3), Blocks.DIAMOND_ORE, 400);
		int sat = daoQuang(do_(Items.DIAMOND_PICKAXE, "tinh_thach", 3), Blocks.IRON_ORE, 50);
		int mem = daoQuang(do_(Items.DIAMOND_PICKAXE, "tinh_thach", 3, "minecraft:silk_touch", 1), Blocks.DIAMOND_ORE, 50);
		kiem("tinh_thach III: them kinh nghiem, khong tao tu so 0", co > goc * 1.4 && co < goc * 1.8 && sat == 0 && mem == 0, "400 quang kim cuong: %d -> %d XP (x%.2f); quang sat %d XP; ep them Silk Touch %d XP", goc, co, (double) co / goc, sat, mem);
		cam(EquipmentSlot.MAINHAND, do_(Items.DIAMOND_PICKAXE, "nhip_mo", 3));
		int trung = 0;
		int capHaste = -1;
		for (int i = 0; i < 400; i++) {
			int c = lam(() -> {
				p.removeAllEffects();
				BlockPos b = CHO.offset(2, 2, 0);
				w.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
				p.gameMode.handleBlockBreakAction(b, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.UP, 319, 0);
				p.gameMode.handleBlockBreakAction(b, ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK, Direction.UP, 319, 0);
				w.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
				return p.hasEffect(MobEffects.HASTE) ? p.getEffect(MobEffects.HASTE).getAmplifier() : -1;
			});
			if (c >= 0) trung++;
			capHaste = Math.max(capHaste, c);
		}
		kiem("nhip_mo III: 20 % moi nhat go ra Haste II", gan(trung / 4.0, 20, 7) && capHaste == 1, "%d/400 nhat, Haste cap %d", trung, capHaste + 1);
	}

	private void giapBac1() {
		cam(EquipmentSlot.LEGS, do_(Items.LEATHER_LEGGINGS, "vung_chai", 3));
		double kb = lam(() -> p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
		double ex = lam(() -> p.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE));
		kiem("vung_chai III", gan(kb, 0.24, 0.001) && gan(ex, 0.3, 0.001), "chong hat lui %.2f, chong hat do no %.2f", kb, ex);
		var h = quai(EntityTypes.HUSK, 1, 0, 40);
		lam(() -> h.doHurtTarget(w, p));
		lam(() -> {
			for (BlockPos b : BlockPos.betweenClosed(CHO.offset(5, 0, 5), CHO.offset(8, 0, 8))) w.setBlock(b, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
		});
		cam(EquipmentSlot.LEGS, ItemStack.EMPTY);
		double thuong = lam(() -> p.getAttributeValue(Attributes.MOVEMENT_SPEED));
		cam(EquipmentSlot.FEET, do_(Items.LEATHER_BOOTS, "buoc_hoa", 2));
		double da = lam(() -> p.getAttributeValue(Attributes.MOVEMENT_SPEED));
		lam(() -> {
			p.setPos(CHO.getX() + 6.5, CHO.getY() + 1, CHO.getZ() + 6.5);
			p.setOnGround(true);
		});
		cho(3);
		double co = lam(() -> p.getAttributeValue(Attributes.MOVEMENT_SPEED));
		lam(() -> ve());
		cho(3);
		double lai = lam(() -> p.getAttributeValue(Attributes.MOVEMENT_SPEED));
		lam(() -> {
			for (BlockPos b : BlockPos.betweenClosed(CHO.offset(5, 0, 5), CHO.offset(8, 0, 8))) w.setBlock(b, Blocks.GLOWSTONE.defaultBlockState(), 2);
		});
		kiem("buoc_hoa II: nhanh hon tren co, het khi roi co", gan(da, thuong, 1e-6) && gan(co / thuong, 1.13, 0.005) && gan(lai, thuong, 1e-6), "da %.4f, co %.4f (+%.0f %%), ve da %.4f", da, co, (co / thuong - 1) * 100, lai);
	}

	private int mon(ItemStack x, int n) {
		return lam(() -> {
			int tong = 0;
			for (int i = 0; i < n; i++) {
				x.setDamageValue(0);
				x.hurtAndBreak(1, p, EquipmentSlot.CHEST);
				tong += x.getDamageValue();
			}
			return tong;
		});
	}

	private void canhThep() {
		int goc = mon(do_(Items.ELYTRA, "minecraft:unbreaking", 3), 8000);
		int co = mon(do_(Items.ELYTRA, "minecraft:unbreaking", 3, "canh_thep", 3), 8000);
		int rieng = mon(do_(Items.ELYTRA, "canh_thep", 3), 8000);
		kiem("canh_thep III: do hao mot nua", gan(rieng / 8000.0, 0.5, 0.03) && gan((double) co / goc, 0.5, 0.06), "8000 lan hao: rieng Canh Thep %d, Unbreaking III %d, ca hai %d (ben gap %.1f)", rieng, goc, co, 8000.0 / co);
	}

	private void mua() {
		ItemStack can = do_(Items.FISHING_ROD, "cau_mua", 3);
		float t0 = lam(() -> EnchantmentHelper.getFishingTimeReduction(w, can, p));
		lenh("weather rain");
		cho(200);
		float t1 = lam(() -> EnchantmentHelper.getFishingTimeReduction(w, can, p));
		int l1 = lam(() -> EnchantmentHelper.getFishingLuckBonus(w, can, p));
		boolean mua = lam(() -> w.isRaining());
		lenh("weather clear");
		cho(200);
		int l0 = lam(() -> EnchantmentHelper.getFishingLuckBonus(w, can, p));
		kiem("cau_mua III: chi khi mua", mua && t0 == 0 && l0 == 0 && t1 == 6 && l1 == 1, "tanh: -%.0f s, may %d; mua: -%.0f s, may +%d", t0, l0, t1, l1);
		cam(EquipmentSlot.CHEST, do_(Items.LEATHER_CHESTPLATE, "toa_thien", 1));
		lam(() -> p.setHealth(5));
		cho(200);
		float dung = mau(p);
		lam(() -> p.setShiftKeyDown(true));
		cho(200);
		float ngoi = mau(p);
		lam(() -> p.setKnownMovement(new Vec3(0.2, 0, 0)));
		lam(() -> p.setHealth(5));
		p.removeAllEffects();
		kiem("toa_thien: dung khong hoi, ngoi yen hoi mau cham", dung == 5 && ngoi >= 9 && ngoi <= 11, "10 giay dung: %.0f mau; 10 giay ngoi: %.0f mau; bung %d", dung, ngoi, lam(() -> p.getFoodData().getFoodLevel()));
	}

	// ---------- bậc 2 ----------
	private void huyetKhe() {
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		StringBuilder b = new StringBuilder();
		boolean ok = true;
		for (int cap = 1; cap <= 2; cap++) {
			cam(EquipmentSlot.MAINHAND, do_(Items.DIAMOND_SWORD, "huyet_khe", cap));
			lam(() -> p.setHealth(1));
			for (int i = 0; i < 31; i++) { // 20 giây chém liên tục
				lam(() -> {
					t.setHealth(t.getMaxHealth());
					p.danh(t);
				});
				cho(13);
			}
			cho(25);
			float them = mau(p) - 1;
			ok &= cap == 1 ? them >= 8 && them <= 14 : them >= 18 - 1 && them <= 25;
			b.append(String.format(Locale.ROOT, "cap %d: +%.0f mau/20 s; ", cap, them));
			lam(() -> p.setHealth(1));
			cho(60);
		}
		kiem("huyet_khe hoi mau co tran", ok, "%s", b);
		double goc = chem(new ItemStack(Items.DIAMOND_SWORD), t, 6, 13, null);
		double sharp = chem(do_(Items.DIAMOND_SWORD, "minecraft:sharpness", 5), t, 6, 13, null);
		ngang("huyet_khe", "kiem kim cuong", goc, sharp, chem(do_(Items.DIAMOND_SWORD, "huyet_khe", 2), t, 6, 13, null));
	}

	/** Hai quái đứng gần, một ở xa, và ba con không bao giờ được dính đòn lan. */
	private List<Mob> hangXom() {
		List<Mob> l = new ArrayList<>();
		l.add(quai(EntityTypes.HUSK, 2, 2, 200));
		l.add(quai(EntityTypes.SPIDER, -2, 2, 200));
		l.add(quai(EntityTypes.HUSK, 12, 2, 200));
		l.add(quai(EntityTypes.VILLAGER, 1.5, 3.2, 200));
		l.add(quai(EntityTypes.WOLF, -1.5, 3.2, 200));
		l.add(quai(EntityTypes.COW, 0, 4, 200));
		return l;
	}

	private float[] mat(List<Mob> l) {
		return lam(() -> {
			float[] a = new float[l.size()];
			for (int i = 0; i < a.length; i++) a[i] = l.get(i).getMaxHealth() - l.get(i).getHealth();
			return a;
		});
	}

	private void lanDung(String ten, List<Mob> l, double moi) {
		float[] a = mat(l);
		kiem(ten + ": lan sang quai gan, tha con xa va dan lang/soi/bo", gan(a[0], moi, 0.6) && gan(a[1], moi, 0.6) && a[2] == 0 && a[3] == 0 && a[4] == 0 && a[5] == 0, "%s", java.util.Arrays.toString(a));
	}

	private void hoiLai(List<Mob> l) {
		lam(() -> l.forEach(m -> {
			m.setHealth(m.getMaxHealth());
			m.removeAllEffects();
			m.setDeltaMovement(Vec3.ZERO);
		}));
	}

	private void diaChan() {
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		var l = hangXom();
		Runnable nhay = () -> {
			p.setOnGround(false);
			p.fallDistance = 1;
		};
		chem(do_(Items.DIAMOND_AXE, "dia_chan", 1), t, 1, 2, () -> p.setOnGround(true));
		float dat0 = mat(l)[0];
		chem(do_(Items.DIAMOND_AXE, "dia_chan", 1), t, 1, 2, nhay);
		lanDung("dia_chan (chi khi chi mang, dung dat: " + dat0 + ")", l, 3);
		kiem("dia_chan lam cham", dat0 == 0 && cap(l.get(0), MobEffects.SLOWNESS) == 1 && cap(t, MobEffects.SLOWNESS) == 1, "cap %d", cap(t, MobEffects.SLOWNESS) + 1);
		double goc = chem(new ItemStack(Items.DIAMOND_AXE), t, 6, 20, nhay);
		double sharp = chem(do_(Items.DIAMOND_AXE, "minecraft:sharpness", 5), t, 6, 20, nhay);
		ngang("dia_chan", "riu kim cuong, chi mang", goc, sharp, chem(do_(Items.DIAMOND_AXE, "dia_chan", 1), t, 6, 20, nhay));
	}

	private void phepBan(String ma, Item vk, double moiCon, double phatDau) {
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		double goc = banNhieu(new ItemStack(vk), t, 10, 20);
		double power = banNhieu(do_(vk, "minecraft:power", 5), t, 10, 20);
		var l = hangXom();
		ItemStack x = do_(vk, ma, 1);
		double dau = banNhieu(x, t, 1, 3) - goc;
		lanDung(ma, l, moiCon);
		kiem(ma + ": con trung dau tien an them", gan(dau, phatDau, 0.6), "+%.2f", dau);
		cho(100);
		double tb = banNhieu(x, t, 12, 20);
		if (ma.equals("mua_sao")) kiem("mua_sao: ban dung nhip hoi chieu thi phat nao cung an them", gan(tb - goc, phatDau, 0.3), "+%.2f", tb - goc);
		ngang(ma, "bang/nhip 1 phat/giay (so voi Power V)", goc, power, tb);
	}

	private void muaSao() {
		phepBan("mua_sao", Items.BOW, 3, 2);
		don();
		var l = hangXom();
		ItemStack x = do_(Items.BOW, "mua_sao", 1);
		cam(EquipmentSlot.MAINHAND, x);
		lam(() -> ban(x, new Vec3(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 2.5)));
		cho(5);
		lanDung("mua_sao ban xuong dat", l, 3);
		lam(() -> w.getEntities((Entity) null, new AABB(CHO).inflate(12), e -> e instanceof AbstractArrow).forEach(Entity::discard));
		hoiLai(l);
		cho(30);
		lam(() -> {
			BlockPos b = CHO.offset(1, 1, 2);
			w.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
			p.gameMode.handleBlockBreakAction(b, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.UP, 319, 0);
			w.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
		});
		kiem("mua_sao: cam cung go vao khoi thi khong no", mat(l)[0] == 0, "%.1f", mat(l)[0]);
	}

	private void bangLan() {
		phepBan("bang_lan", Items.CROSSBOW, 1.5, 1.5);
		don();
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		var l = hangXom();
		ItemStack x = do_(Items.CROSSBOW, "bang_lan", 1);
		cam(EquipmentSlot.MAINHAND, x);
		lam(() -> ban(x, t.position().add(0, 1.2, 0)));
		cho(20);
		int dong = lam(() -> l.get(1).getTicksFrozen()); // nhện; xác sống vốn miễn đóng băng
		kiem("bang_lan: cham va dong bang that", cap(t, MobEffects.SLOWNESS) == 2 && cap(l.get(0), MobEffects.SLOWNESS) == 1 && dong > 5 && lam(() -> l.get(5).getTicksFrozen()) == 0, "slowness %d/%d, do dong %d tick, con bo %d", cap(t, MobEffects.SLOWNESS) + 1, cap(l.get(0), MobEffects.SLOWNESS) + 1, dong, lam(() -> l.get(5).getTicksFrozen()));
	}

	private double nem(ItemStack x, LivingEntity t) {
		lam(() -> {
			t.setHealth(t.getMaxHealth());
			ThrownTrident d = new ThrownTrident(w, p, x);
			d.pickup = AbstractArrow.Pickup.DISALLOWED;
			Vec3 h = t.position().add(0, 1.2, 0).subtract(d.position());
			Projectile.spawnProjectileUsingShoot(d, w, x, h.x, h.y, h.z, 2.5F, 0);
		});
		cho(4);
		double a = lam(() -> t.getMaxHealth() - t.getHealth());
		lam(() -> w.getEntities((Entity) null, new AABB(CHO).inflate(12), e -> e instanceof AbstractArrow).forEach(Entity::discard));
		return a;
	}

	private double nemNhieu(ItemStack x, LivingEntity t, int n) {
		double a = 0;
		for (int i = 0; i < n; i++) {
			a += nem(x, t);
			cho(24);
			lam(() -> t.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 2.5, 0, 0));
		}
		return a / n;
	}

	private void dinhBa() {
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		double goc = nemNhieu(new ItemStack(Items.TRIDENT), t, 6);
		double imp = nemNhieu(do_(Items.TRIDENT, "minecraft:sharpness", 5), t, 6); // Sharpness gắn ép chỉ để làm mốc
		var l = hangXom();
		double y0 = lam(() -> l.get(0).getY());
		double dau = nem(do_(Items.TRIDENT, "voi_rong", 1), t) - goc;
		lanDung("voi_rong", l, 2);
		cho(16);
		double cao = lam(() -> l.get(0).getY()) - y0;
		kiem("voi_rong: con trung an them, bay hat len troi, bo dung yen", gan(dau, 2, 0.6) && cao > 2 && lam(() -> l.get(5).getY()) - y0 < 0.5, "+%.2f, len cao %.1f khoi, bo %.1f", dau, cao, lam(() -> l.get(5).getY()) - y0);
		cho(100);
		ngang("voi_rong", "dinh ba nem 1,4 s/lan", goc, imp, nemNhieu(do_(Items.TRIDENT, "voi_rong", 1), t, 8));
		don();
		var t2 = quai(EntityTypes.HUSK, 0, 2, 1000);
		var l2 = hangXom();
		dau = nem(do_(Items.TRIDENT, "hai_than", 1), t2) - goc;
		lanDung("hai_than (troi nang)", l2, 3);
		kiem("hai_than: +5, ban duoc Conduit Power", gan(dau, 5, 0.6) && cap(p, MobEffects.CONDUIT_POWER) == 0, "+%.2f", dau);
		boolean lua = lam(() -> t2.isOnFire() || !w.getBlockState(CHO.offset(0, 1, 2)).isAir());
		kiem("hai_than: khong chay, khong dat lua", !lua, "%s", lua);
		cho(80);
		ngang("hai_than", "dinh ba nem 1,4 s/lan", goc, imp, nemNhieu(do_(Items.TRIDENT, "hai_than", 1), t2, 9));
	}

	private void thienThach() {
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		Runnable roi = () -> {
			p.setOnGround(false);
			p.fallDistance = 5;
		};
		double goc = chem(new ItemStack(Items.MACE), t, 5, 34, roi);
		var l = hangXom();
		chem(do_(Items.MACE, "thien_thach", 1), t, 1, 3, () -> {
			p.setOnGround(true);
			p.fallDistance = 0;
		});
		float thap = mat(l)[0];
		hoiLai(l);
		double tron = chem(new ItemStack(Items.MACE), t, 1, 3, roi);
		LOG.info("chuy KHONG phep, roi 5 khoi: con chinh {}, hang xom {}", tron, java.util.Arrays.toString(mat(l)));
		hoiLai(l);
		cho(20);
		soi = true;
		double co = chem(do_(Items.MACE, "thien_thach", 1), t, 1, 3, roi);
		soi = false;
		lanDung("thien_thach (danh thuong: " + thap + ")", l, 4);
		boolean chay = lam(() -> t.isOnFire());
		int khoi = lam(() -> (int) BlockPos.betweenClosedStream(CHO.offset(-6, 1, -6), CHO.offset(6, 3, 6)).filter(b -> !w.getBlockState(b).isAir()).count());
		kiem("thien_thach: dot nan nhan, khong dat lua xuong khoi", thap == 0 && chay && khoi == 0, "chay %s, %d khoi la", chay, khoi);
		lam(() -> t.clearFire());
		cho(40);
		double sharp = chem(do_(Items.MACE, "minecraft:sharpness", 5), t, 5, 34, roi);
		ngang("thien_thach", "chuy, roi 5 khoi", goc, sharp, co);
	}

	private void kySi() {
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		double goc = chem(new ItemStack(Items.DIAMOND_SPEAR), t, 6, 22, null);
		double sharp = chem(do_(Items.DIAMOND_SPEAR, "minecraft:sharpness", 5), t, 6, 22, null);
		double bo = chem(do_(Items.DIAMOND_SPEAR, "ky_si", 3), t, 6, 22, null);
		var ngua = quai(EntityTypes.HORSE, 0, 0, 30);
		lam(() -> p.startRiding(ngua, true, false));
		cho(3);
		double cuoi = chem(do_(Items.DIAMOND_SPEAR, "ky_si", 3), t, 6, 22, null);
		kiem("ky_si III: di bo khong them, cuoi ngua them", lam(() -> p.isPassenger()) && gan(bo, goc, 0.05) && gan(cuoi - goc, 1.8, 0.1) && cap(ngua, MobEffects.SPEED) == 1, "bo %.2f, cuoi %.2f, ngua Speed %d", bo, cuoi, cap(ngua, MobEffects.SPEED) + 1);
		ngang("ky_si", "giao kim cuong (tren ngua)", goc, sharp, cuoi);
	}

	/** Bộ phép mạnh nhất gắn được cùng lúc so với chỉ Sharpness V / Power V: không được hơn quá 35 %. */
	private void chongPhep() {
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		String s = "minecraft:sharpness";
		double kiem = chem(do_(Items.DIAMOND_SWORD, s, 5), t, 4, 13, null);
		chong("kiem Sharpness V + Loi An + Huyet Khe", kiem, chem(do_(Items.DIAMOND_SWORD, s, 5, "loi_an", 1, "huyet_khe", 2), t, 12, 13, null));
		cho(130);
		lam(() -> p.setShiftKeyDown(true));
		chong("kiem Sharpness V + Dich Anh (luon ngoi)", kiem, chem(do_(Items.DIAMOND_SWORD, s, 5, "dich_anh", 1), t, 20, 13, () -> p.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 0.5, 0, 0)));
		lam(this::ve);
		for (int giap = 0; giap <= 20; giap += 10) {
			double riu = chemMoi(do_(Items.DIAMOND_AXE, s, 5), giap, 12, 20);
			chong("riu Sharpness V + Xe Giap III + Loi An + Huyet Khe, dich " + giap + " giap", riu, chemMoi(do_(Items.DIAMOND_AXE, s, 5, "xe_giap", 3, "loi_an", 1, "huyet_khe", 2), giap, 12, 20));
		}
		double cung = banNhieu(do_(Items.BOW, "minecraft:power", 5), t, 6, 20);
		chong("cung Power V + Dau San II + Phuong Hoang", cung, banNhieu(do_(Items.BOW, "minecraft:power", 5, "dau_san", 2, "phuong_hoang", 1), t, 12, 20));
		double giao = chem(do_(Items.DIAMOND_SPEAR, s, 5), t, 4, 22, null);
		cho(130);
		lenh("time set 18000");
		chong("giao Vet Trang III + Loi An, dem", giao, chem(do_(Items.DIAMOND_SPEAR, "vet_trang", 3, "loi_an", 1), t, 12, 22, null));
		var ngua = quai(EntityTypes.HORSE, 0, 0, 30);
		lam(() -> p.startRiding(ngua, true, false));
		cho(3);
		chong("giao Vet Trang III + Ky Si III, dem, tren ngua", giao, chem(do_(Items.DIAMOND_SPEAR, "vet_trang", 3, "ky_si", 3), t, 6, 22, null));
		chong("giao Sharpness V + Ky Si III, tren ngua", giao, chem(do_(Items.DIAMOND_SPEAR, s, 5, "ky_si", 3), t, 6, 22, null));
		lenh("time set 6000");
	}

	private void chong(String ten, double moc, double co) {
		bangSatThuong.put(ten, String.format(Locale.ROOT, "chi Sharpness V/Power V %.2f, ca bo %.2f (+%.0f %%)", moc, co, (co / moc - 1) * 100));
		kiem("chong phep: " + ten, co <= moc * 1.35, "%.2f / %.2f = +%.0f %%", co, moc, (co / moc - 1) * 100);
	}

	/** Hai người đánh chung một con, và nỏ ba tên chạm cùng tick: phép không được mở lại cửa cho đòn đáng lẽ bị chặn. */
	private void mienDon() {
		double[] dcDinhBa = new double[1];
		String sharp = "minecraft:sharpness";
		Nguoi p2 = lam(() -> {
			Nguoi x = new Nguoi(w, "KiemPhep2");
			x.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
			x.snapTo(CHO.getX() + 1.5, CHO.getY() + 1, CHO.getZ() + 0.5, 0, 0);
			w.addNewPlayer(x);
			x.setItemSlot(EquipmentSlot.MAINHAND, do_(Items.DIAMOND_SWORD, sharp, 5));
			return x;
		});
		cho(5);
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		StringBuilder b = new StringBuilder();
		boolean ok = true;
		for (String ma : new String[] {"", "voi_rong", "hai_than"}) {
			double a = nem(ma.isEmpty() ? new ItemStack(Items.TRIDENT) : do_(Items.TRIDENT, ma, 1), t);
			double hai = lam(() -> {
				float cu = t.getHealth();
				p2.danh(t);
				return (double) (cu - t.getHealth());
			});
			b.append(String.format(Locale.ROOT, "%s: dinh ba %.1f, nguoi 2 sau 4 tick %.1f; ", ma.isEmpty() ? "doi chung" : ma, a, hai));
			ok &= hai <= (ma.isEmpty() ? 99 : dcDinhBa[0] + 0.05);
			if (ma.isEmpty()) dcDinhBa[0] = hai;
			lam(() -> {
				t.removeAllEffects();
				t.setDeltaMovement(Vec3.ZERO);
				t.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 2.5, 0, 0);
			});
			cho(90);
		}
		for (String ma : new String[] {"", "loi_an", "dich_anh"}) {
			boolean ngoi = ma.equals("dich_anh");
			ItemStack x = ma.isEmpty() ? do_(Items.DIAMOND_SWORD, sharp, 5) : do_(Items.DIAMOND_SWORD, sharp, 5, ma, 1);
			lam(() -> {
				t.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 2.5, 180, 0);
				p.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 0.5, 0, 0);
				p.setShiftKeyDown(ngoi);
			});
			if (!ngoi) chem(x, t, 3, 13, null);
			double a = chem(x, t, 1, 2, null);
			double hai = lam(() -> {
				float cu = t.getHealth();
				p2.danh(t);
				return (double) (cu - t.getHealth());
			});
			ok &= hai < 0.05 && (ma.isEmpty() || a > 11);
			b.append(String.format(Locale.ROOT, "%s: nguoi 1 %.1f, nguoi 2 sau 2 tick %.1f; ", ma.isEmpty() ? "doi chung" : ma, a, hai));
			cho(130);
		}
		kiem("hai nguoi cung danh: nhat thu hai van bi chan nhu khong co phep", ok, "%s", b);
		lam(() -> {
			p2.discard();
			ve();
			t.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 2.5, 0, 0);
		});
		b.setLength(0);
		double goc = 0;
		ok = true;
		for (String ma : new String[] {"", "bang_lan", "phuong_hoang"}) {
			ItemStack x = ma.isEmpty() ? new ItemStack(Items.CROSSBOW) : do_(Items.CROSSBOW, ma, 1);
			cam(EquipmentSlot.MAINHAND, x);
			cho(70);
			lam(() -> {
				t.setHealth(t.getMaxHealth());
				for (int i = 0; i < 3; i++) ban(x, t.position().add(0, 1.2, 0));
			});
			cho(6);
			double a = lam(() -> (double) (t.getMaxHealth() - t.getHealth()));
			if (ma.isEmpty()) goc = a;
			ok &= a <= goc + (ma.equals("phuong_hoang") ? 5.5 : 2.5) + (ma.isEmpty() ? 0 : 0.01) && (ma.isEmpty() || a > goc);
			b.append(String.format(Locale.ROOT, "%s %.1f; ", ma.isEmpty() ? "no khong phep" : ma, a));
		}
		kiem("no ba ten cham cung tick: chi mot mui an them", ok, "%s", b);
	}

	/** Đổi khối đỡ dưới mũi tên nhiều lần (như piston): chỉ lần cắm đầu được nổ, dù chiêu đã hồi. */
	private void tenNoMotLan() {
		for (String ma : new String[] {"mua_sao", "phuong_hoang"}) {
			don();
			var h = quai(EntityTypes.HUSK, 2, 2, 400);
			lam(() -> {
				for (int y = 1; y <= 5; y++) w.setBlock(CHO.offset(0, y, 2), Blocks.STONE.defaultBlockState(), 2);
				p.snapTo(CHO.getX() + 0.5, CHO.getY() + 8, CHO.getZ() + 0.5, 0, 0);
			});
			ItemStack x = do_(Items.BOW, ma, 1);
			cam(EquipmentSlot.MAINHAND, x);
			lam(() -> {
				p.snapTo(CHO.getX() + 0.5, CHO.getY() + 8, CHO.getZ() + 0.5, 0, 0);
				h.snapTo(CHO.getX() + 2.5, CHO.getY() + 4, CHO.getZ() + 2.5, 0, 0);
				h.setNoGravity(true);
				ban(x, new Vec3(CHO.getX() + 0.5, CHO.getY() + 6, CHO.getZ() + 2.5));
			});
			cho(6);
			lam(() -> p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY));
			float dau = lam(() -> h.getMaxHealth() - h.getHealth());
			StringBuilder b = new StringBuilder();
			int con = 0;
			for (int y = 5; y >= 1; y--) {
				int cao = y;
				lam(() -> w.setBlock(CHO.offset(0, cao, 2), Blocks.AIR.defaultBlockState(), 3));
				cho(70);
				b.append(String.format(Locale.ROOT, "%.0f ", lam(() -> h.getMaxHealth() - h.getHealth())));
				con = lam(() -> w.getEntities((Entity) null, new AABB(CHO).inflate(12), e -> e instanceof AbstractArrow).size());
			}
			float cuoi = lam(() -> h.getMaxHealth() - h.getHealth());
			kiem(ma + ": khoi do ten doi 5 lan van chi no lan dau", dau > 2 && cuoi == dau && con == 1, "lan dau %.0f mau, sau moi lan roi: %s, ten con %d", dau, b, con);
		}
	}

	/** Boss của mod dq-boss dựng trên golem sắt, enderman (thẻ dqboss) dính đòn lan; golem và enderman thường thì không. */
	private void bossRieng() {
		StringBuilder b = new StringBuilder();
		boolean ok = true;
		for (String ma : new String[] {"mua_sao", "loi_an", "thien_thach", "niet_ban", "dap_van"}) {
			don();
			var t = quai(EntityTypes.HUSK, 0, 2, 1000);
			var golem = quai(EntityTypes.IRON_GOLEM, 2, 2, 400);
			var ender = quai(EntityTypes.ENDERMAN, -2, 2, 400);
			var nha = quai(EntityTypes.IRON_GOLEM, 1.2, 3.6, 400);
			var la = quai(EntityTypes.ENDERMAN, -1.2, 3.6, 400);
			lam(() -> {
				golem.addTag("dqboss");
				ender.addTag("dqboss");
			});
			switch (ma) {
				case "mua_sao" -> banNhieu(do_(Items.BOW, ma, 1), t, 1, 4);
				case "loi_an" -> {
					lam(() -> p.setOnGround(false));
					chem(do_(Items.DIAMOND_AXE, ma, 1), t, 4, 20, null);
				}
				case "thien_thach" -> chem(do_(Items.MACE, ma, 1), t, 1, 2, () -> {
					p.setOnGround(false);
					p.fallDistance = 5;
				});
				case "niet_ban" -> {
					cam(EquipmentSlot.CHEST, do_(Items.LEATHER_CHESTPLATE, ma, 1));
					lam(() -> {
						p.setHealth(6);
						t.doHurtTarget(w, p);
					});
				}
				default -> {
					cam(EquipmentSlot.FEET, do_(Items.LEATHER_BOOTS, ma, 1));
					roi(10);
				}
			}
			float[] a = mat(List.of(golem, ender, nha, la));
			ok &= a[0] > 1.4 && a[1] > 1.4 && a[2] == 0 && a[3] == 0;
			b.append(ma).append(' ').append(java.util.Arrays.toString(a)).append("; ");
		}
		kiem("don lan trung boss golem/enderman, tha golem va enderman thuong", ok, "[golem boss, enderman boss, golem nha, enderman thuong] %s", b);
	}

	private void khienHon() {
		var h = quai(EntityTypes.HUSK, 1, 0, 40);
		lam(() -> h.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(2));
		cam(EquipmentSlot.CHEST, do_(Items.LEATHER_CHESTPLATE, "khien_hon", 1));
		lam(() -> {
			p.setHealth(18);
			h.doHurtTarget(w, p);
		});
		float khoe = lam(() -> p.getAbsorptionAmount());
		cho(12);
		lam(() -> {
			p.setHealth(8);
			h.doHurtTarget(w, p);
		});
		float yeu = lam(() -> p.getAbsorptionAmount());
		int khang = cap(p, MobEffects.RESISTANCE);
		cho(12);
		lam(() -> {
			p.removeAllEffects();
			p.setAbsorptionAmount(0);
			p.setHealth(8);
			h.doHurtTarget(w, p);
		});
		float lan2 = lam(() -> p.getAbsorptionAmount());
		cho(900);
		lam(() -> {
			p.setHealth(8);
			h.doHurtTarget(w, p);
		});
		float sau = lam(() -> p.getAbsorptionAmount());
		kiem("khien_hon: chi bat khi duoi 40 % mau, hoi 45 s", khoe == 0 && yeu == 8 && khang == 0 && lan2 == 0 && sau == 8, "khoe %.0f, yeu %.0f (Resistance %d), danh tiep %.0f, sau 45 s %.0f", khoe, yeu, khang + 1, lan2, sau);
	}

	private void tanAnh() {
		var h = quai(EntityTypes.HUSK, 1, 0, 40);
		lam(() -> h.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(2));
		ItemStack quan = do_(Items.LEATHER_LEGGINGS, "tan_anh", 2);
		quan.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
		cam(EquipmentSlot.LEGS, quan);
		int an = 0;
		int cham = 0;
		int trung = 0;
		for (int i = 0; i < 300; i++) {
			trung += lam(() -> {
				p.removeAllEffects();
				h.removeAllEffects();
				p.setHealth(20);
				return h.doHurtTarget(w, p) ? 1 : 0;
			});
			if (cap(p, MobEffects.INVISIBILITY) >= 0) an++;
			if (cap(h, MobEffects.SLOWNESS) >= 0) cham++;
			cho(11);
		}
		kiem("tan_anh II: 20 % moi don", trung > 100 && gan(100.0 * an / trung, 20, 8) && an == cham, "%d/%d don trung lam mo di, %d lan ke danh khung lai", an, trung, cham);
		don();
		var l = hangXom();
		var xa = quai(EntityTypes.HUSK, 13, 13, 40);
		cam(EquipmentSlot.HEAD, do_(Items.LEATHER_HELMET, "linh_giac", 1));
		cho(45);
		int dung = cap(l.get(0), MobEffects.GLOWING);
		lam(() -> p.setLastClientInput(new Input(false, false, false, false, false, true, false)));
		cho(45);
		kiem("linh_giac: ngoi thi quai trong 16 khoi sang", dung < 0 && cap(l.get(0), MobEffects.GLOWING) == 0 && cap(l.get(2), MobEffects.GLOWING) == 0 && cap(l.get(5), MobEffects.GLOWING) < 0 && cap(xa, MobEffects.GLOWING) < 0,
			"dung %d, ngoi gan %d, 12 khoi %d, bo %d, ngoai 16 khoi %d", dung, cap(l.get(0), MobEffects.GLOWING), cap(l.get(2), MobEffects.GLOWING), cap(l.get(5), MobEffects.GLOWING), cap(xa, MobEffects.GLOWING));
	}

	/** Husk đeo cánh lượn bằng vật lý thật của server; mỗi tick kéo về chỗ cũ để khỏi ra khỏi vùng nạp. Trả {khối đi được, khối tụt xuống}. */
	private double[] luon(Vec3 day, int soTick) {
		float yaw = 0;
		var h = quai(EntityTypes.HUSK, 0, 0, 40);
		lam(() -> {
			h.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
			h.snapTo(CHO.getX() + 0.5, CHO.getY() + 40, CHO.getZ() + 0.5, yaw, 0);
			h.setYHeadRot(yaw);
			h.setYBodyRot(yaw);
			h.setOnGround(false);
			h.setDeltaMovement(new Vec3(-Math.sin(Math.toRadians(yaw)) * 0.9, 0, Math.cos(Math.toRadians(yaw)) * 0.9));
		});
		lenh("data merge entity " + h.getUUID() + " {FallFlying:1b,NoGravity:0b}");
		double[] tong = new double[4];
		lam(() -> moiTick = () -> {
			tong[0] += Math.hypot(h.getX() - CHO.getX() - 0.5, h.getZ() - CHO.getZ() - 0.5);
			tong[1] += CHO.getY() + 40 - h.getY();
			tong[2]++;
			if (h.isFallFlying()) tong[3]++;
			if (tong[2] % 20 == 0) h.push(day);
			h.snapTo(CHO.getX() + 0.5, CHO.getY() + 40, CHO.getZ() + 0.5, yaw, 0);
			h.setYHeadRot(yaw);
			h.setYBodyRot(yaw);
		});
		cho(soTick);
		lam(() -> {
			moiTick = null;
			h.discard();
		});
		return tong;
	}

	private void macChongNo() {
		String no = "minecraft:blast_protection";
		p.setItemSlot(EquipmentSlot.HEAD, do_(Items.DIAMOND_HELMET, no, 4));
		p.setItemSlot(EquipmentSlot.LEGS, do_(Items.DIAMOND_LEGGINGS, no, 4, "vung_chai", 3));
		p.setItemSlot(EquipmentSlot.FEET, do_(Items.DIAMOND_BOOTS, no, 4));
	}

	private void thuanGio() {
		Vec3[] luc = new Vec3[4];
		StringBuilder b = new StringBuilder();
		boolean ok = true;
		for (int cap = 1; cap <= 3; cap++) {
			cam(EquipmentSlot.CHEST, do_(Items.ELYTRA, "thuan_gio", cap));
			for (int yaw = 0; yaw < 360; yaw += 45) {
				Vec3 huong = new Vec3(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw)));
				float y = yaw;
				lam(() -> {
					p.day.clear();
					moiTick = () -> {
						p.snapTo(CHO.getX() + 0.5, CHO.getY() + 40 + (p.tickCount & 1), CHO.getZ() + 0.5, y, 0);
						p.setOnGround(false);
						p.setKnownMovement(huong.scale(1.2).add(0, -0.1, 0));
						if (!p.isFallFlying()) p.startFallFlying();
					};
				});
				cho(64);
				List<Vec3> d = lam(() -> {
					moiTick = null;
					return List.copyOf(p.day);
				});
				Vec3 v = d.isEmpty() ? Vec3.ZERO : d.getLast();
				if (yaw == 0) luc[cap] = v;
				ok &= d.size() >= 3 && d.size() <= 4 && gan(v.dot(huong), 0.05 * cap, 0.012 * cap) && Math.abs(v.y) < 0.02 * cap && v.subtract(huong.scale(v.dot(huong))).horizontalDistance() < 0.01;
				b.append(String.format(Locale.ROOT, "%d:%.3f/%.3f ", yaw, v.dot(huong), v.y));
			}
			b.append("| ");
		}
		kiem("thuan_gio: moi giay day mot lan dung huong bay, 8 huong x 3 cap (huong:toi/len)", ok, "%s", b);
		double[] giap = new double[2];
		for (int i = 0; i < 2; i++) {
			int k = i;
			lam(() -> {
				if (k == 1) macChongNo();
				p.day.clear();
				moiTick = () -> {
					p.snapTo(CHO.getX() + 0.5, CHO.getY() + 40 + (p.tickCount & 1), CHO.getZ() + 0.5, 0, 0);
					p.setOnGround(false);
					p.setKnownMovement(new Vec3(0, -0.1, 1.2));
					if (!p.isFallFlying()) p.startFallFlying();
				};
			});
			cho(64);
			giap[i] = lam(() -> {
				moiTick = null;
				return p.day.isEmpty() ? 0 : p.day.getLast().z;
			});
		}
		kiem("thuan_gio III: mac Blast Protection IV ba mon + Vung Chai III van day nhu thuong", giap[0] > 0.13 && gan(giap[0], giap[1], 0.005), "khong giap %.3f, du giap %.3f", giap[0], giap[1]);
		lam(() -> {
			for (EquipmentSlot o : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET}) p.setItemSlot(o, ItemStack.EMPTY);
		});
		p.stopFallFlying();
		double[] goc = luon(Vec3.ZERO, 400);
		b.setLength(0);
		ok = goc[3] >= 390;
		double truoc = goc[0];
		for (int cap = 1; cap <= 3; cap++) {
			double[] a = luon(luc[cap], 400);
			ok &= a[0] > truoc * 1.05;
			truoc = a[0];
			b.append(String.format(Locale.ROOT, ", cap %d %.0f khoi (+%.0f %%)", cap, a[0], (a[0] / goc[0] - 1) * 100));
		}
		kiem("thuan_gio: 20 giay luon ngang bang vat ly cua server voi luc day do duoc", ok, "khong phep %.0f khoi (tut %.0f)%s", goc[0], goc[1], b);
	}

	// ---------- bậc 3 ----------
	private void tuong(net.minecraft.world.level.block.state.BlockState x, int x0, int x1, int z0, int z1) {
		for (BlockPos b : BlockPos.betweenClosed(CHO.offset(x0, 1, z0), CHO.offset(x1, 4, z1))) w.setBlock(b, x, 2);
	}

	/** Dựng cảnh, ngồi chém một nhát Dịch Ảnh vào husk đứng ở z rồi xem có nhảy không; dọn cảnh sau khi đo. */
	private boolean thu(StringBuilder b, String ten, ItemStack k, Mob t, double z, boolean nhay, Runnable canh) {
		lenh("scoreboard players reset " + p.getScoreboardName());
		lam(() -> {
			t.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + z, 180, 0);
			t.setYHeadRot(180);
			t.setYBodyRot(180);
			canh.run();
			p.setShiftKeyDown(true);
		});
		Vec3 cu = new Vec3(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 0.5);
		float yaw = lam(() -> t.getYRot());
		double them = chem(k, t, 1, 1, () -> {
			p.snapTo(cu.x, cu.y, cu.z, 0, 0);
			t.setYRot(yaw);
		});
		double di = lam(() -> p.position().subtract(cu).horizontalDistance());
		lam(() -> {
			for (BlockPos o : BlockPos.betweenClosed(CHO.offset(-4, 1, 1), CHO.offset(4, 5, 8))) w.setBlock(o, Blocks.AIR.defaultBlockState(), 2);
			for (BlockPos o : BlockPos.betweenClosed(CHO.offset(-4, 0, 1), CHO.offset(4, 0, 8))) w.setBlock(o, Blocks.GLOWSTONE.defaultBlockState(), 2);
		});
		b.append(String.format(Locale.ROOT, "%s z=%.2f: di %.1f khoi, mau %.0f; ", ten, z, di, them));
		return nhay ? gan(di, z + 1, 0.3) : di < 0.3;
	}

	private void dichAnh() {
		var t = quai(EntityTypes.HUSK, 0, 3, 1000);
		ItemStack k = do_(Items.DIAMOND_SWORD, "dich_anh", 1);
		lam(() -> {
			t.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 3.5, 180, 0); // nhìn về phía người chơi
			t.setYHeadRot(180);
			t.setYBodyRot(180);
		});
		chem(k, t, 1, 1, null);
		double dung = lam(() -> p.getZ() - t.getZ());
		Runnable lai = () -> p.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 0.5, 0, 0);
		lam(() -> p.setShiftKeyDown(true));
		cho(3);
		double dau = chem(k, t, 1, 1, lai);
		double sau = lam(() -> p.getZ() - t.getZ());
		float huong = lam(() -> net.minecraft.util.Mth.wrapDegrees(p.getYRot()));
		kiem("dich_anh: chi khi ngoi, hien sau lung va quay mat vao dich", dung < 0 && gan(sau, 1.5, 0.3) && gan(Math.abs(huong), 180, 5), "dung: lech %.1f; ngoi: lech %.1f, huong nhin %.0f do", dung, sau, huong);
		chem(k, t, 1, 1, lai);
		double hoi = lam(() -> p.getZ() - t.getZ());
		kiem("dich_anh: con hoi thi khong nhay", hoi < 0, "%.1f", hoi);
		var da = Blocks.BEDROCK.defaultBlockState();
		StringBuilder b = new StringBuilder();
		boolean ok = true;
		// z của husk: 3,5 (giữa khối) và 3,69 (áp lưng sát tường ở z = 4)
		for (double z : new double[] {3.5, 3.69}) {
			ok &= thu(b, "tuong day 1 khoi", k, t, z, false, () -> tuong(da, -3, 3, 4, 4));
			ok &= thu(b, "tuong day 3 khoi", k, t, z, false, () -> tuong(da, -3, 3, 4, 6));
			ok &= thu(b, "kinh mong", k, t, z, false, () -> tuong(Blocks.GLASS_PANE.defaultBlockState(), -3, 3, 4, 4));
			ok &= thu(b, "cua so ngang dau", k, t, z, false, () -> w.setBlock(CHO.offset(0, 2, 4), da, 2));
			ok &= thu(b, "lava sau lung", k, t, z, false, () -> {
				for (int i = 4; i <= 6; i++) w.setBlock(CHO.offset(0, 0, i), Blocks.LAVA.defaultBlockState(), 2);
			});
			ok &= thu(b, "vuc sau lung", k, t, z, false, () -> {
				for (int i = 4; i <= 6; i++) w.setBlock(CHO.offset(0, 0, i), Blocks.AIR.defaultBlockState(), 2);
			});
			ok &= thu(b, "co cao", k, t, z, true, () -> w.setBlock(CHO.offset(0, 1, 5), Blocks.SHORT_GRASS.defaultBlockState(), 2));
			ok &= thu(b, "trong trai", k, t, z, true, () -> { });
		}
		// tường chéo: husk ở góc, lưng quay về khe giữa hai khối chạm góc
		ok &= thu(b, "goc cheo", k, t, 3.5, false, () -> {
			w.setBlock(CHO.offset(0, 1, 4), da, 2);
			w.setBlock(CHO.offset(0, 2, 4), da, 2);
			w.setBlock(CHO.offset(-1, 1, 3), da, 2);
			w.setBlock(CHO.offset(-1, 2, 3), da, 2);
			t.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 3.5, 225, 0);
			t.setYHeadRot(225);
			t.setYBodyRot(225);
		});
		// chém qua khe: tường kín từ ngang ngực trở lên hoặc song sắt chắn giữa người và husk
		ok &= thu(b, "chem qua khe chan tuong", k, t, 3.5, false, () -> {
			for (int x = -3; x <= 3; x++) w.setBlock(CHO.offset(x, 2, 2), da, 2);
		});
		ok &= thu(b, "chem qua song sat", k, t, 3.5, false, () -> tuong(Blocks.IRON_BARS.defaultBlockState(), -3, 3, 2, 2));
		kiem("dich_anh: khong xuyen tuong, khong qua khe, khong ra lava/vuc; trong trai thi nhay", ok, "%s", b);
		lam(() -> p.setShiftKeyDown(false));
		double goc = chem(new ItemStack(Items.DIAMOND_SWORD), t, 6, 13, null);
		double sharp = chem(do_(Items.DIAMOND_SWORD, "minecraft:sharpness", 5), t, 6, 13, null);
		lam(() -> p.setShiftKeyDown(true));
		cho(130);
		double co = chem(k, t, 20, 13, () -> p.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 0.5, 0, 0));
		ngang("dich_anh", "kiem kim cuong (luon ngoi)", goc, sharp, co);
		kiem("dich_anh: nhat dich anh an them 4", gan(dau - goc, 4, 0.3), "+%.2f", dau - goc);
	}


	private void loiAn() {
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		double goc = chem(new ItemStack(Items.DIAMOND_SWORD), t, 6, 13, null);
		double sharp = chem(do_(Items.DIAMOND_SWORD, "minecraft:sharpness", 5), t, 6, 13, null);
		ItemStack k = do_(Items.DIAMOND_SWORD, "loi_an", 1);
		StringBuilder b = new StringBuilder();
		var l = hangXom();
		Runnable khongQuet = () -> p.setOnGround(false); // mỗi nhát đều phải lơ lửng, không thì đòn quét của kiếm lẫn vào số đo lan
		boolean ok = true;
		for (int i = 1; i <= 8; i++) {
			hoiLai(l);
			double a = chem(k, t, 1, 13, khongQuet) - goc;
			ok &= gan(a, i % 4 == 0 ? 6 : 0, 0.3);
			b.append(String.format(Locale.ROOT, "%.1f ", a));
			if (i == 4) lanDung("loi_an nhat thu 4", l, 3);
		}
		kiem("loi_an: dung nhat thu 4 moi no", ok, "them moi nhat: %s", b);
		cho(130);
		var sat = List.of((Mob) quai(EntityTypes.HUSK, 0.8, 2, 400), (Mob) quai(EntityTypes.HUSK, -0.8, 2, 400));
		b.setLength(0);
		ok = true;
		float quet = 0;
		for (int i = 1; i <= 8; i++) {
			hoiLai(sat);
			TIA_SET.set(0);
			double a = chem(k, t, 1, 13, () -> p.setOnGround(true)) - goc;
			float[] q = mat(sat);
			int tia = TIA_SET.get();
			if (i == 1) quet = q[0];
			// nhát thường: không con nào ăn thêm, không tia nào; nhát thứ tư: đúng một chùm (tối đa 3 tia), con chính +6 và có thể dính một tia 3
			ok &= quet > 0.5 && (i % 4 != 0
				? gan(a, 0, 0.3) && tia == 0 && gan(q[0], quet, 0.3) && gan(q[1], quet, 0.3)
				: a > 5.7 && a < 9.3 && tia >= 1 && tia <= 3 && q[0] > quet - 0.3 && q[0] < quet + 9.3 && q[1] > quet - 0.3 && q[1] < quet + 9.3);
			b.append(String.format(Locale.ROOT, "%.1f(%.1f,%.1f)/%d tia ", a, q[0], q[1], tia));
		}
		kiem("loi_an: don quet nhieu con van bon nhat moi mot chum set, nhat thuong khong con nao an them", ok, "con chinh an them (hai con ben mat)/so tia: %s", b);
		lam(() -> sat.forEach(Entity::discard));
		cho(130);
		chem(k, t, 3, 13, null);
		cho(130);
		double tre = chem(k, t, 1, 13, null) - goc;
		kiem("loi_an: nghi 6 giay thi mat an", gan(tre, 0, 0.3), "%.1f", tre);
		cho(130);
		Runnable roi = () -> {
			p.setOnGround(false);
			p.fallDistance = 5;
		};
		double chuy = chem(new ItemStack(Items.MACE), t, 2, 34, roi);
		hoiLai(l);
		ItemStack kc = do_(Items.MACE, "loi_an", 1);
		double tong = chem(kc, t, 4, 34, roi) * 4;
		lanDung("loi_an tren chuy dang roi", l, 3);
		kiem("loi_an tren chuy: chi them 6", gan(tong - chuy * 4, 6, 0.5), "4 nhat them %.1f", tong - chuy * 4);
		cho(130);
		ngang("loi_an", "kiem kim cuong", goc, sharp, chem(k, t, 20, 13, null));
	}

	private void phuongHoang() {
		phepBan("phuong_hoang", Items.BOW, 5, 5);
		don();
		var l = hangXom();
		ItemStack x = do_(Items.CROSSBOW, "phuong_hoang", 1);
		cam(EquipmentSlot.MAINHAND, x);
		lam(() -> ban(x, new Vec3(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 2.5)));
		cho(5);
		lanDung("phuong_hoang ban no xuong dat", l, 5);
		int khoi = lam(() -> (int) BlockPos.betweenClosedStream(CHO.offset(-6, 1, -6), CHO.offset(6, 3, 6)).filter(b -> !w.getBlockState(b).isAir()).count());
		kiem("phuong_hoang: khong pha khoi, khong dat lua", khoi == 0 && lam(() -> w.getBlockState(CHO.offset(0, 0, 2)).is(Blocks.GLOWSTONE)), "%d khoi la", khoi);
	}

	private void nietBan() {
		var h = quai(EntityTypes.HUSK, 1, 0, 400);
		var l = hangXom();
		lam(() -> h.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(2));
		cam(EquipmentSlot.CHEST, do_(Items.LEATHER_CHESTPLATE, "niet_ban", 1));
		lam(() -> {
			p.setHealth(16);
			h.doHurtTarget(w, p);
		});
		int khoe = cap(p, MobEffects.REGENERATION);
		cho(12);
		lam(() -> {
			p.setHealth(6);
			h.doHurtTarget(w, p);
		});
		float ngay = mau(p);
		int hoi = cap(p, MobEffects.REGENERATION);
		lanDung("niet_ban", l, 5);
		cho(110);
		float sau = mau(p);
		kiem("niet_ban: duoi 1/4 mau thi bung chay, hoi dan", khoe < 0 && hoi == 2 && sau - ngay >= 7 && sau - ngay <= 9, "con %.1f mau, 5 giay sau %.1f mau", ngay, sau);
		lam(() -> {
			p.removeAllEffects();
			p.setHealth(6);
			h.doHurtTarget(w, p);
		});
		kiem("niet_ban: 5 phut moi co lai", cap(p, MobEffects.REGENERATION) < 0, "Regeneration %d", cap(p, MobEffects.REGENERATION));
		lenh("scoreboard players reset " + p.getScoreboardName());
		cho(12);
		boolean chet = lam(() -> {
			p.setHealth(1);
			h.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(30);
			h.doHurtTarget(w, p);
			return p.isDeadOrDying();
		});
		kiem("niet_ban: don ket lieu van chet (khong bat tu)", chet && cap(p, MobEffects.REGENERATION) < 0, "chet %s", chet);
		lam(() -> {
			p.discard();
			p = new Nguoi(w);
			p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
			ve();
			w.addNewPlayer(p);
		});
		cho(5);
	}

	private final Runnable treo = () -> {
		p.snapTo(CHO.getX() + 0.5, CHO.getY() + 40 + (p.tickCount & 1), CHO.getZ() + 0.5, 0, 0);
		p.setOnGround(false);
		p.setKnownMovement(new Vec3(0, -0.1, 1));
		if (!p.isFallFlying()) p.startFallFlying();
	};

	private void ngoi(boolean co) {
		lam(() -> p.setLastClientInput(co ? new Input(false, false, false, false, false, true, false) : Input.EMPTY));
	}

	private void cuoiGio() {
		cam(EquipmentSlot.CHEST, do_(Items.ELYTRA, "cuoi_gio", 1));
		lam(() -> moiTick = treo);
		cho(60);
		int khong = lam(() -> p.day.size());
		int mon0 = lam(() -> p.getItemBySlot(EquipmentSlot.CHEST).getDamageValue());
		ngoi(true);
		cho(3);
		Vec3 dau = lam(() -> p.day.isEmpty() ? Vec3.ZERO : p.day.getFirst());
		int mon1 = lam(() -> p.getItemBySlot(EquipmentSlot.CHEST).getDamageValue());
		cho(480);
		int lan = lam(() -> p.day.size());
		ngoi(false);
		kiem("cuoi_gio: bam ngoi khi luon thi duoc day len, 8 giay mot lan", khong == 0 && dau.y > 0.9 && dau.y < 1.3 && Math.abs(dau.x) + Math.abs(dau.z) < 0.05 && lan >= 3 && lan <= 4, "khong ngoi %d lan; goi day dau %.2f,%.2f,%.2f; 24 giay giu ngoi: %d lan", khong, dau.x, dau.y, dau.z, lan);
		kiem("cuoi_gio: hao 4 do ben moi lan", mon1 - mon0 >= 4 && mon1 - mon0 <= 5, "%d", mon1 - mon0);

		// giáp chống nổ
		lam(() -> {
			moiTick = null;
			p.stopFallFlying();
			ve();
		});
		cho(5);
		lam(() -> macChongNo());
		cho(5);
		double khangDat = lam(() -> p.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE));
		lenh("scoreboard players reset " + p.getScoreboardName());
		lam(() -> {
			p.day.clear();
			moiTick = treo;
		});
		cho(30);
		ngoi(true);
		cho(3);
		double giap = lam(() -> p.day.isEmpty() ? 0 : p.day.getFirst().y);
		ngoi(false);
		lam(() -> {
			moiTick = null;
			p.stopFallFlying();
			ve();
		});
		cho(5);
		double khangSau = lam(() -> p.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE));
		kiem("cuoi_gio: Blast Protection IV + Vung Chai III khong lam mat luc day, xuong dat thi khang no tro lai", gan(giap, dau.y, 0.02) && khangDat > 0.9 && gan(khangSau, khangDat, 1e-6), "khong giap %.3f, du giap %.3f; khang no luc dung dat %.2f, sau khi bay %.2f", dau.y, giap, khangDat, khangSau);

		// cánh sắp hỏng
		StringBuilder b = new StringBuilder();
		boolean ok = true;
		for (int bk = 0; bk <= 3; bk += 3) for (int con = 1; con <= 8; con++) {
			int vo = 0;
			int day = 0;
			int thap = 99;
			for (int n = 0; n < 4; n++) {
				ItemStack x = bk == 0 ? do_(Items.ELYTRA, "cuoi_gio", 1) : do_(Items.ELYTRA, "cuoi_gio", 1, "minecraft:unbreaking", bk);
				x.setDamageValue(x.getMaxDamage() - con);
				lenh("scoreboard players set " + p.getScoreboardName() + " dq.gio 0");
				lam(() -> {
					p.stopFallFlying();
					p.setItemSlot(EquipmentSlot.CHEST, x);
					p.day.clear();
					moiTick = treo;
				});
				ngoi(true);
				cho(45);
				ngoi(false);
				day += lam(() -> p.day.size());
				ItemStack sau = lam(() -> p.getItemBySlot(EquipmentSlot.CHEST).copy());
				if (!sau.is(Items.ELYTRA)) vo++;
				else thap = Math.min(thap, sau.getMaxDamage() - sau.getDamageValue());
			}
			ok &= vo == 0 && thap >= 1 && (con >= 7 ? day > 0 : con > 5 || day == 0);
			b.append(String.format(Locale.ROOT, "%d%s: day %d/4, vo %d, con lai it nhat %d; ", con, bk > 0 ? "+Unb3" : "", day, vo, thap));
		}
		kiem("cuoi_gio: canh con it do ben khong bao gio vo", ok, "%s", b);

		// người, dân làng đứng cạnh
		Nguoi p2 = lam(() -> {
			Nguoi x = new Nguoi(w, "KiemPhep2");
			x.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
			x.snapTo(CHO.getX() + 2, CHO.getY() + 40, CHO.getZ() + 0.5, 0, 0);
			w.addNewPlayer(x);
			return x;
		});
		var lang = quai(EntityTypes.VILLAGER, 0, 0, 20);
		lam(() -> lang.setNoGravity(true));
		double[] xa = new double[2];
		for (String ma : new String[] {"cuoi_gio", "thuan_gio"}) {
			cam(EquipmentSlot.CHEST, do_(Items.ELYTRA, ma, ma.equals("cuoi_gio") ? 1 : 3));
			lenh("scoreboard players set " + p.getScoreboardName() + " dq.gio 0");
			lam(() -> {
				p.day.clear();
				p2.day.clear();
				moiTick = () -> {
					treo.run();
					xa[1] = Math.max(xa[1], lang.getDeltaMovement().length());
					p2.snapTo(p.getX() + 1.5, p.getY(), p.getZ(), 0, 0);
					p2.setDeltaMovement(Vec3.ZERO);
					lang.snapTo(p.getX(), p.getY(), p.getZ() - 2, 0, 0);
					lang.setDeltaMovement(Vec3.ZERO);
				};
			});
			ngoi(true);
			cho(45);
			ngoi(false);
			int toi = lam(() -> p.day.size());
			int ban = lam(() -> p2.day.size());
			kiem(ma + ": khong hat nguoi choi cach 1,5 khoi, dan lang cach 2 khoi", toi > 0 && ban == 0 && xa[1] < 0.02, "nguoi dung duoc day %d lan; ban ben canh %d lan; dan lang van toc lon nhat %.3f", toi, ban, xa[1]);
		}
		lam(() -> {
			moiTick = null;
			p2.discard();
		});
	}

	private void roi(double cao) {
		lam(() -> {
			p.snapTo(CHO.getX() + 0.5, CHO.getY() + 1 + cao, CHO.getZ() + 0.5, 0, 0);
			p.setOnGround(false);
			p.fallDistance = 0.1;
		});
		cho(2);
		lam(() -> {
			p.snapTo(CHO.getX() + 0.5, CHO.getY() + 1, CHO.getZ() + 0.5, 0, 0);
			p.setOnGround(true);
			p.causeFallDamage(cao, 1, w.damageSources().fall());
			p.resetFallDistance();
			p.fallDistance = 0;
		});
	}

	private void dapVan() {
		var l = hangXom();
		cam(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
		roi(10);
		float goc = 20 - mau(p);
		float khong = mat(l)[0];
		lam(() -> p.setHealth(20));
		cam(EquipmentSlot.FEET, do_(Items.LEATHER_BOOTS, "dap_van", 1));
		roi(3);
		float thap = mat(l)[0];
		cho(45);
		lam(() -> p.setHealth(20));
		roi(10);
		float co = 20 - mau(p);
		lanDung("dap_van (roi 3 khoi: " + thap + ", giay thuong: " + khong + ")", l, 4);
		kiem("dap_van: roi 10 khoi do dau", khong == 0 && thap == 0 && goc >= 5 && co <= goc * 0.5, "giay thuong mat %.1f, Dap Van mat %.1f", goc, co);
		hoiLai(l);
		cho(45);
		roi(6);
		var nhe = quai(EntityTypes.HUSK, 0, 2, 200);
		lam(() -> nhe.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0));
		cho(45);
		roi(6);
		Vec3 vang = lam(() -> nhe.getDeltaMovement());
		kiem("dap_van: hat quai ra xa nguoi", vang.z > 0.1 && Math.abs(vang.x) < 0.05, "van toc %.2f,%.2f,%.2f", vang.x, vang.y, vang.z);
		lam(() -> nhe.discard());
		hoiLai(l);
		cho(45);
		roi(6);
		kiem("khong sot marker nao", lam(() -> w.getEntities((Entity) null, new AABB(CHO).inflate(40), e -> e.getType() == EntityTypes.MARKER).isEmpty()), "");
		kiem("dap_van: dung lai duoc nhieu lan", mat(l)[0] > 3, "lan 2: %.1f", mat(l)[0]);
	}

	// ---------- hiệu năng ----------
	private void hieuNang() {
		cam(EquipmentSlot.HEAD, do_(Items.DIAMOND_HELMET, "linh_giac", 1));
		cam(EquipmentSlot.CHEST, do_(Items.ELYTRA, "thuan_gio", 3, "canh_thep", 3));
		cam(EquipmentSlot.LEGS, do_(Items.DIAMOND_LEGGINGS, "tan_anh", 2, "vung_chai", 3));
		cam(EquipmentSlot.FEET, do_(Items.DIAMOND_BOOTS, "buoc_hoa", 2, "dap_van", 1));
		cam(EquipmentSlot.MAINHAND, do_(Items.TRIDENT, "hai_luu", 1));
		double ns = lam(() -> {
			for (int i = 0; i < 20000; i++) EnchantmentHelper.tickEffects(w, p);
			long t = System.nanoTime();
			for (int i = 0; i < 20000; i++) {
				p.tickCount++;
				EnchantmentHelper.tickEffects(w, p);
			}
			return (System.nanoTime() - t) / 20000.0;
		});
		kiem("chi phi moi tick khi mac du do", ns * 10 < 300_000, "%.1f micro giay/nguoi/tick, 10 nguoi %.3f ms", ns / 1000, ns * 10 / 1e6);
		double gio = lam(() -> {
			var f = s.getFunctions().get(Identifier.fromNamespaceAndPath("dq", "phep/gio")).get();
			var nguon = s.createCommandSourceStack().withSuppressedOutput();
			for (int i = 0; i < 5000; i++) s.getFunctions().execute(f, nguon);
			long a = System.nanoTime();
			for (int i = 0; i < 5000; i++) s.getFunctions().execute(f, nguon);
			return (System.nanoTime() - a) / 5e6;
		});
		kiem("ham chay moi tick (dong ho hoi chieu)", gio < 50, "%.1f micro giay/tick ca server", gio);
		ItemStack vk = do_(Items.DIAMOND_SWORD, "loi_an", 1, "huyet_khe", 2);
		var bia = quai(EntityTypes.HUSK, 0, 2, 1000);
		double dk = lam(() -> {
			var nguonDon = w.damageSources().playerAttack(p);
			for (int i = 0; i < 20000; i++) EnchantmentHelper.modifyDamage(w, vk, bia, nguonDon, 7);
			long a = System.nanoTime();
			for (int i = 0; i < 20000; i++) EnchantmentHelper.modifyDamage(w, vk, bia, nguonDon, 7);
			return (System.nanoTime() - a) / 2e7;
		});
		kiem("xet dieu kien hoi chieu moi nhat danh", dk < 50, "%.2f micro giay", dk);
		lam(() -> bia.discard());
		var t = quai(EntityTypes.HUSK, 0, 2, 1000);
		hangXom();
		for (String ma : new String[] {"dich_anh", "loi_an", "phuong_hoang/trung", "hai_than", "mua_sao/trung", "bang_lan"}) {
			lam(() -> p.danh(t));
			double us = lam(() -> {
				var nguon = s.createCommandSourceStack().withSuppressedOutput().withEntity(t).withPosition(t.position());
				var f = s.getFunctions().get(Identifier.fromNamespaceAndPath("dq", "phep/" + ma)).get();
				long tong = 0;
				for (int i = 0; i < 60; i++) {
					s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "scoreboard players reset KiemPhep");
					s.getCommands().performPrefixedCommand(nguon, "scoreboard players set @s dq.an 3");
					s.getCommands().performPrefixedCommand(nguon, "scoreboard players set @s dq.an.t 2000000000");
					t.setHealth(1000);
					long a = System.nanoTime();
					s.getFunctions().execute(f, nguon);
					if (i >= 20) tong += System.nanoTime() - a;
				}
				return tong / 40e3;
			});
			kiem("chi phi mot lan no " + ma, us < 3000, "%.0f micro giay", us);
		}
	}
}
