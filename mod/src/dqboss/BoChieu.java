package dqboss;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Bộ chiêu của từng boss. */
final class BoChieu {
	private BoChieu() {}

	// ---------- Dùng chung ----------
	private static ParticleOptions vun(Block b) {
		return new BlockParticleOption(ParticleTypes.BLOCK, b.defaultBlockState());
	}

	private static void hieu(Tran t, ServerPlayer p, Holder<MobEffect> e, int tick, int cap) {
		p.addEffect(new MobEffectInstance(e, tick, cap), t.boss);
	}

	private static void cam(Mob m, EquipmentSlot o, net.minecraft.world.level.ItemLike i) {
		m.setItemSlot(o, new ItemStack(i));
		m.setDropChance(o, 0);
	}

	/** Mỗi người thêm vào thì thêm nửa con quái phụ. */
	private static int so(Tran t, int goc) {
		return goc + (t.gan.size() - 1) / 2;
	}

	private static BiFunction<Vec3, Vec3, Entity> hinhMon(Tran t, String id, double co) {
		return (c, v) -> Ve.mon(t.w, id, c, Ve.yaw(v), co);
	}

	/** Vật rơi từ trên xuống đúng lúc vòng nổ. */
	private static Chieu.Dien vatRoi(Tran t, List<Vec3> tam, String khoi, double co, int bao) {
		List<Entity> v = new ArrayList<>();
		int cao = 14;
		return i -> {
			if (i == 0) for (Vec3 c : tam) v.add(t.vat(Ve.khoi(t.w, khoi, c.add(0, cao, 0), co), bao + 12));
			if (i <= bao) for (int k = 0; k < v.size(); k++) {
				double x = (double) i / bao;
				Vec3 c = tam.get(k);
				v.get(k).setPos(c.x, c.y + cao * (1 - x * x * x), c.z);
			}
			return i < bao;
		};
	}

	private static Chieu.Dien keoTheo(Tran t, Chieu.Dien chinh, Chieu.Dien phu) {
		return i -> {
			if (i == 0) t.nen(phu);
			return chinh.tick(i);
		};
	}

	// ---------- 1. Mộc Tinh Cổ Thụ ----------
	static Chieu.Dien reTroi(Tran t) {
		return Mau.vongNo(t, Mau.chan(t, 1, 5), 1.7, 22, 0x5E8C31, c -> {
			for (int i = 0; i < 3; i++) t.vat(Ve.khoi(t.w, "mangrove_roots", Mau.quanh(t, c, 0, 1.1), 0.75), 34);
			Ve.hat(t.w, vun(Blocks.ROOTED_DIRT), c, 20, 0.8, 0.3, 0.8, 0.1);
			Ve.am(t.w, c, SoundEvents.CREAKING_ATTACK, 1.2, 0.7);
		}, p -> {
			if (t.danh(p, 8, false)) hieu(t, p, MobEffects.SLOWNESS, 40, 4);
		});
	}

	static Chieu.Dien muaGai(Tran t) {
		return Mau.banLoat(t, () -> Mau.quat(t, 2, 13), 18, 0.85, 26, 0x8BC34A, hinhMon(t, "arrow", 1.4), 0.35, ParticleTypes.COMPOSTER,
			() -> Ve.am(t.w, t.bung(), SoundEvents.BOGGED_SHEAR, 2, 0.6), p -> t.danh(p, 7, false), null);
	}

	static Chieu.Dien baoTu(Tran t) {
		return Mau.nenRoi(t, Mau.vung(t, Mau.chan(t, 1, 6), 2.6, 26, 120, 20, 0x7CB342, ParticleTypes.SPORE_BLOSSOM_AIR, p -> {
			t.danh(p, 2, true);
			hieu(t, p, MobEffects.POISON, 45, 0);
		}), 30);
	}

	static Chieu.Dien mamSong(Tran t) {
		return Mau.goi(t, so(t, 3), 24, 0x9CCC65, (i, c) -> {
			Mob m = t.goi(EntityTypes.BOGGED, "Mầm Sống", c, 16, 1, 300, false, x -> {
				x.setNoAi(true);
				Tran.dat(x, Attributes.SCALE, 0.6);
				cam(x, EquipmentSlot.HEAD, Items.FLOWERING_AZALEA);
			}, null);
			if (m == null) return;
			t.nen(k -> {
				if (t.boss == null || !Tran.conSong(m)) return false;
				if (k % 10 == 5) Ve.duong(t.w, ParticleTypes.HAPPY_VILLAGER, m.position().add(0, 0.8, 0), t.bung(), 0.8);
				float max = t.boss.getMaxHealth();
				float tran = max * t.loai.tranHoi(t.gd);
				if (k % 20 == 19 && t.boss.getHealth() < tran) t.boss.setHealth(Math.min(tran, t.boss.getHealth() + max * 0.01f));
				return true;
			});
		});
	}

	// ---------- 2. Thợ Mỏ Quên Lãng ----------
	static Chieu.Dien nemThuocNo(Tran t) {
		List<Vec3> c = Mau.chan(t, 1, 4);
		Vec3 a = t.bung();
		List<Entity> v = new ArrayList<>();
		Chieu.Dien no = Mau.vongNo(t, c, 2.7, 26, 0xE53935, x -> {
			Ve.hat(t.w, ParticleTypes.EXPLOSION, x.add(0, 0.6, 0), 3, 0.7, 0);
			Ve.am(t.w, x, SoundEvents.GENERIC_EXPLODE, 1.6, 1);
		}, p -> {
			t.danh(p, 10, false);
			Tran.day(p, Mau.huong(t.boss.position(), p.position()).scale(0.5).add(0, 0.45, 0));
		});
		return i -> {
			if (i == 0) {
				for (int k = 0; k < c.size(); k++) v.add(t.vat(Ve.khoi(t.w, "tnt", a, 0.8), 26));
				Ve.am(t.w, a, SoundEvents.TNT_PRIMED, 1.5, 1);
			}
			double x = Math.min(1, i / 18.0);
			for (int k = 0; k < v.size(); k++) {
				Vec3 q = a.lerp(c.get(k), x).add(0, Math.sin(Math.PI * x) * 4, 0);
				v.get(k).setPos(q.x, q.y, q.z);
			}
			return no.tick(i);
		};
	}

	static Chieu.Dien sapHam(Tran t) {
		List<Vec3> c = Mau.chan(t, 3, 7);
		return keoTheo(t, Mau.vongNo(t, c, 1.9, 24, 0x9E9E9E, x -> {
			Ve.hat(t.w, vun(Blocks.COBBLED_DEEPSLATE), x.add(0, 0.3, 0), 25, 0.8, 0.3, 0.8, 0.1);
			Ve.vo(t.w, x, Blocks.COBBLED_DEEPSLATE, 1.5, 0.6);
		}, p -> {
			if (t.danh(p, 9, false)) hieu(t, p, MobEffects.SLOWNESS, 40, 1);
		}), vatRoi(t, c, "cobbled_deepslate", 1.6, 24));
	}

	static Chieu.Dien daoNgam(Tran t) {
		return new Chieu.Dien() {
			private Vec3 c;
			private final int bao = Mau.bao(t, 18);

			@Override
			public boolean tick(int i) {
				if (i == 0) {
					t.an(true);
					Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_DIG, 1.5, 1.4);
				}
				if (t.muc == null) {
					t.an(false);
					return false;
				}
				if (i < 40) {
					// vệt đất đuổi theo mục tiêu, chậm hơn người chạy một chút
					Vec3 a = t.boss.position();
					Vec3 h = Mau.huong(a, t.muc.position());
					double d = Math.min(0.26, a.distanceTo(t.muc.position()));
					Vec3 b = Ve.tren(t.w, a.add(h.scale(d)));
					t.boss.setPos(b.x, b.y, b.z);
					if (i % 2 == 0) Ve.hat(t.w, vun(Blocks.DEEPSLATE), b.add(0, 0.1, 0), 12, 0.5, 0.1, 0.5, 0.1);
					if (i % 8 == 0) Ve.vo(t.w, b, Blocks.GRAVEL, 1.5, 0.6);
					c = b;
					return true;
				}
				int k = i - 40;
				if (k == 0) Ve.tranPhap(t, c, 2.5, 0xFFB300, bao);
				if (k < bao) {
					if (k % 3 == 0) Ve.vong(t.w, Ve.bui(0xFFB300, 1.6), c, 2.5 * (1 - 0.7 * k / bao));
					return true;
				}
				t.an(false);
				Ve.hat(t.w, vun(Blocks.DEEPSLATE), c.add(0, 0.5, 0), 50, 1, 0.6, 1, 0.2);
				Ve.am(t.w, c, SoundEvents.WARDEN_EMERGE, 1.5, 1.6);
				for (ServerPlayer p : t.trong(c, 2.5)) {
					t.danh(p, 10, false);
					Tran.day(p, new Vec3(0, 0.8, 0));
				}
				return false;
			}

			@Override
			public void dut() {
				t.an(false);
			}
		};
	}

	static Chieu.Dien tatDen(Tran t) {
		return Mau.goi(t, so(t, 2), 22, 0x455A64, (i, c) -> {
			if (i == 0) for (ServerPlayer p : t.gan) {
				hieu(t, p, MobEffects.DARKNESS, 140, 0);
				Ve.am(t.w, p.position(), SoundEvents.WARDEN_NEARBY_CLOSEST, 1, 0.8);
			}
			t.goi(EntityTypes.HUSK, "Bóng Ma Thợ Mỏ", c, 22, 4, 500, false, m -> {
				cam(m, EquipmentSlot.MAINHAND, Items.STONE_PICKAXE);
				cam(m, EquipmentSlot.HEAD, Items.COPPER_HELMET);
			}, null);
		});
	}

	// ---------- 3. Pharaoh Cát Lún ----------
	static Chieu.Dien locCat(Tran t) {
		int n = Math.min(4, 1 + t.gan.size());
		List<Vec3> c = new ArrayList<>();
		Map<UUID, Integer> da = new java.util.HashMap<>();
		for (int i = 0; i < n; i++) c.add(Mau.nen(t, Mau.quanh(t, t.boss.position(), 2, 5)));
		int bao = Mau.bao(t, 22);
		Chieu.Dien d = i -> {
			for (int k = 0; k < c.size(); k++) {
				Vec3 v = c.get(k);
				if (i < bao) {
					if (i == 0) Ve.tranPhap(t, v, 1.4, 0xE6C35C, bao);
				} else if (!t.gan.isEmpty()) {
					ServerPlayer p = t.gan.get(k % t.gan.size());
					v = Mau.nen(t, v.add(Mau.huong(v, p.position()).scale(0.17)));
					c.set(k, v);
				}
				if (i % 2 == 0) for (int y = 0; y < 5; y++) {
					double g = i * 0.6 + y * 1.3;
					double r = 0.3 + y * 0.28;
					Ve.hat(t.w, y % 2 == 0 ? vun(Blocks.SAND) : ParticleTypes.CLOUD, v.add(Math.cos(g) * r, y * 0.75 + 0.2, Math.sin(g) * r), 2, 0.1, 0);
				}
				if (i >= bao) for (ServerPlayer p : t.trong(v, 1.2)) {
					if (i - da.getOrDefault(p.getUUID(), -99) < 25) continue;
					da.put(p.getUUID(), i);
					t.danh(p, 6, false);
					Tran.day(p, new Vec3(t.rnd.nextGaussian() * 0.25, 0.85, t.rnd.nextGaussian() * 0.25));
				}
			}
			if (i % 20 == 0 && !c.isEmpty()) Ve.am(t.w, c.getFirst(), SoundEvents.BREEZE_WHIRL, 1.5, 0.6);
			return i < 150;
		};
		return Mau.nenRoi(t, d, 26);
	}

	static Chieu.Dien catLun(Tran t) {
		return Mau.hut(t, () -> Mau.nen(t, t.muc == null ? t.boss.position() : t.muc.position()), 6, 24, 50, 0.16, 2.6, 0xD9A441, vun(Blocks.SAND), c -> {
			Ve.hat(t.w, vun(Blocks.SAND), c.add(0, 0.5, 0), 60, 1.4, 0.6, 1.4, 0.2);
			Ve.vo(t.w, c, Blocks.SAND, 2, 0.5);
		}, p -> {
			t.danh(p, 11, false);
			hieu(t, p, MobEffects.SLOWNESS, 40, 2);
		});
	}

	static Chieu.Dien loiNguyen(Tran t) {
		List<ServerPlayer> bi = new ArrayList<>(t.gan);
		java.util.Collections.shuffle(bi, new java.util.Random(t.rnd.nextLong()));
		List<ServerPlayer> chon = new ArrayList<>(bi.subList(0, Math.min(2, bi.size())));
		List<Vec3> c = new ArrayList<>();
		return i -> {
			chon.removeIf(p -> !t.trongTran(p)); // người đã đi khỏi sân thì hết nợ
			if (i < 50) {
				if (i % 5 == 0) for (ServerPlayer p : chon) {
					Ve.vong(t.w, Ve.bui(0x6A1B9A, 1.6), p.position(), 3.2);
					if (i % 10 == 0) Ve.am(t.w, p.position(), SoundEvents.HUSK_AMBIENT, 1, 0.5 + i * 0.015);
				}
				if (i == 0) for (ServerPlayer p : chon) p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Bạn dính lời nguyền! Vòng tím sẽ nổ ở chỗ nó dừng lại").withColor(0xCE93D8));
				return true;
			}
			if (i == 50) {
				for (ServerPlayer p : chon) c.add(Mau.nen(t, p.position()));
				t.nen(Mau.vongNo(t, c, 3.2, 18, 0x8E24AA, x -> {
					Ve.hat(t.w, ParticleTypes.WITCH, x.add(0, 0.8, 0), 60, 1.5, 0.3);
					Ve.am(t.w, x, SoundEvents.EVOKER_FANGS_ATTACK, 2, 0.6);
				}, p -> {
					if (t.danh(p, 10, true)) hieu(t, p, MobEffects.WEAKNESS, 80, 0);
				}));
			}
			return i < 70;
		};
	}

	static Chieu.Dien veBinhMo(Tran t) {
		return Mau.goi(t, so(t, 3), 24, 0xFFD54F, (i, c) -> t.goi(EntityTypes.HUSK, "Vệ Binh Lăng Mộ", c, 26, 5, 700, false, m -> {
			cam(m, EquipmentSlot.MAINHAND, Items.GOLDEN_SPEAR);
			cam(m, EquipmentSlot.HEAD, Items.GOLDEN_HELMET);
			cam(m, EquipmentSlot.CHEST, Items.GOLDEN_CHESTPLATE);
		}, null));
	}

	static Chieu.Dien daoMatTroi(Tran t) {
		return Mau.tiaXoay(t, 2, 11, 24, 80, 4.2, 0xFFC107, ParticleTypes.FLAME, p -> {
			if (t.danh(p, 9, false)) p.igniteForSeconds(3);
		});
	}

	// ---------- 4. Tướng Quân Không Đầu ----------
	static Chieu.Dien nemDau(Tran t) {
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				Vec3 a = t.dinh();
				if (i < 20) {
					if (i % 3 == 0) Ve.hat(t.w, ParticleTypes.SOUL_FIRE_FLAME, a, 8, 0.3, 0.03);
					if (i == 0) Ve.am(t.w, a, SoundEvents.WITHER_SKELETON_AMBIENT, 2, 0.5);
					return true;
				}
				cam(t.boss, EquipmentSlot.HEAD, Items.AIR);
				List<Mau.Dan> ds = new ArrayList<>();
				for (ServerPlayer p : t.gan) if (ds.size() < 3) ds.add(new Mau.Dan(a, p.position().subtract(a).normalize().scale(0.3), t.vatBao(Ve.khoi(t.w, "jack_o_lantern", a, 0.9), 104), p, 100));
				Ve.am(t.w, a, SoundEvents.WITCH_CELEBRATE, 2, 0.6);
				Chieu.Dien b = Mau.bay(t, ds, 0.5, ParticleTypes.SOUL_FIRE_FLAME, p -> {}, c -> {
					Ve.hat(t.w, ParticleTypes.EXPLOSION, c, 4, 0.8, 0);
					Ve.am(t.w, c, SoundEvents.GENERIC_EXPLODE, 1.5, 1.2);
					for (ServerPlayer p : t.gan) if (p.position().add(0, 1, 0).distanceTo(c) < 2.8 && t.danh(p, 11, false)) p.igniteForSeconds(3);
				});
				t.nen(k -> {
					if (b.tick(k)) return true;
					dut();
					return false;
				});
				return false;
			}

			@Override
			public void dut() {
				if (t.boss != null) cam(t.boss, EquipmentSlot.HEAD, Items.JACK_O_LANTERN);
			}
		};
	}

	static Chieu.Dien xungPhong(Tran t) {
		return Mau.lao(t, t.gd >= 3 ? 4 : 3, 13, 1.5, 18, 0.85, 0x40C4FF, ParticleTypes.SOUL_FIRE_FLAME, p -> t.danh(p, 10, false), null);
	}

	static Chieu.Dien phongBaTram(Tran t) {
		int bao = Mau.bao(t, 20);
		return i -> {
			Vec3 c = t.boss.position();
			if (i % 4 == 0) Ve.vong(t.w, Ve.bui(0x40C4FF, 1.7), c, 4.3);
			if (i < bao) {
				if (i % 5 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + i * 0.05);
				return true;
			}
			if (i % 5 == 0) {
				t.vungTay();
				Ve.am(t.w, c, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5, 0.7);
				for (int k = 0; k < 6; k++) Ve.hat(t.w, ParticleTypes.SWEEP_ATTACK, c.add(Math.cos(k * 1.05 + i) * 3, 1.3, Math.sin(k * 1.05 + i) * 3), 1, 0, 0);
			}
			if ((i - bao) % 12 == 0) for (ServerPlayer p : t.trong(c, 4.3)) t.danh(p, 7, false);
			return i < bao + 50;
		};
	}

	static Chieu.Dien amBinh(Tran t) {
		return Mau.goi(t, so(t, 3), 24, 0x4DD0E1, (i, c) -> t.goi(EntityTypes.VEX, "Âm Binh", c.add(0, 1.5, 0), 12, 5, 500, false, m -> cam(m, EquipmentSlot.MAINHAND, Items.IRON_AXE), null));
	}

	static Chieu.Dien xuTram(Tran t) {
		List<Vec3> c = Mau.chan(t, 0, 0);
		return keoTheo(t, Mau.vongNo(t, c, 3.1, 30, 0x00B0FF, x -> {
			Ve.hat(t.w, ParticleTypes.EXPLOSION, x.add(0, 0.5, 0), 3, 0.8, 0);
			Ve.hat(t.w, ParticleTypes.SOUL_FIRE_FLAME, x.add(0, 0.4, 0), 40, 1.5, 0.1);
			Ve.am(t.w, x, SoundEvents.ANVIL_LAND, 1.6, 0.5);
		}, p -> t.danh(p, 17, false)), vatRoi(t, c, "damaged_anvil", 2.6, 30));
	}

	// ---------- 5. Heo Vương Cuồng Nộ ----------
	static Chieu.Dien huc(Tran t) {
		return Mau.lao(t, t.gd >= 2 ? 3 : 2, 18, 1.7, 22, 0.95, 0xFF7043, ParticleTypes.CRIMSON_SPORE, p -> t.danh(p, 13, false), () -> {
			Ve.am(t.w, t.boss.position(), SoundEvents.ANVIL_LAND, 1.5, 0.6);
			Ve.hat(t.w, ParticleTypes.EXPLOSION, t.bung(), 3, 1, 0);
			t.choang(90, "Heo Vương đâm sầm vào tường, choáng rồi! Đánh đi, đau thêm một nửa!");
		});
	}

	static Chieu.Dien giamDat(Tran t) {
		return Mau.song(t, () -> t.boss.position(), 11, 22, 0.55, 0xFF5722, vun(Blocks.NETHERRACK), p -> {
			t.danh(p, 11, false);
			Tran.day(p, new Vec3(0, 0.75, 0));
		});
	}

	static Chieu.Dien gamThet(Tran t) {
		return Mau.goi(t, so(t, 2), 26, 0xFFAB40, (i, c) -> {
			if (i == 0) Ve.am(t.w, t.boss.position(), SoundEvents.RAVAGER_ROAR, 3, 0.6);
			// piglin thường bỏ qua ai mặc đồ vàng, mà đi Nether thì hầu như ai cũng mặc; loài Brute thì không nể
			t.goi(EntityTypes.PIGLIN_BRUTE, "Cận Vệ Heo", c, 24, 6, 600, false, m -> {
				cam(m, EquipmentSlot.MAINHAND, Items.GOLDEN_SWORD);
				cam(m, EquipmentSlot.CHEST, Items.GOLDEN_CHESTPLATE);
			}, null);
		});
	}

	static Chieu.Dien lanDungNham(Tran t) {
		Vec3 a = t.boss.position();
		List<Chieu.Dien> ds = new ArrayList<>();
		for (ServerPlayer p : t.gan) if (ds.size() < 3) {
			Vec3 h = Mau.huong(a, p.position());
			List<Vec3> c = new ArrayList<>();
			for (int i = 1; i <= 6; i++) c.add(Mau.nen(t, a.add(h.scale(i * 2.4))));
			ds.add(Mau.vung(t, c, 1.5, 22, 80, 12, 0xFF6D00, ParticleTypes.FLAME, x -> {
				if (t.danh(x, 5, true)) x.igniteForSeconds(2);
			}));
		}
		return Mau.nenRoi(t, Mau.noi(ds, 1), 30);
	}

	static Chieu.Dien daiDiaChan(Tran t) {
		return new Chieu.Dien() {
			private Vec3 c;

			@Override
			public boolean tick(int i) {
				if (i == 0) {
					t.an(true);
					Ve.am(t.w, t.boss.position(), SoundEvents.HOGLIN_ANGRY, 3, 0.5);
					Ve.hat(t.w, ParticleTypes.CLOUD, t.boss.position(), 40, 1, 0.2);
				}
				if (i == 8) {
					c = Mau.nen(t, t.muc == null ? t.boss.position() : t.muc.position());
					Ve.tranPhap(t, c, 4.6, 0xFF3D00, 28);
				}
				if (i >= 8 && i % 4 == 0) Ve.vong(t.w, Ve.bui(0xFF3D00, 2), c, 4.6 * (1 - 0.7 * (i - 8) / 28));
				if (i < 36) return true;
				if (t.trong(c)) t.boss.teleportTo(c.x, c.y, c.z);
				t.an(false);
				Ve.hat(t.w, ParticleTypes.EXPLOSION, c.add(0, 0.5, 0), 6, 1.8, 0);
				Ve.am(t.w, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5);
				for (ServerPlayer p : t.trong(c, 4.6)) {
					t.danh(p, 15, false);
					Tran.day(p, Mau.huong(c, p.position()).scale(0.7).add(0, 0.6, 0));
				}
				return false;
			}

			@Override
			public void dut() {
				t.an(false);
			}
		};
	}

	// ---------- 6. Băng Vương Tuyết Vực ----------
	static Chieu.Dien baoTuyet(Tran t) {
		return Mau.anToan(t, Math.max(2, (t.gan.size() + 1) / 2), 2.6, 60, 1, 5, 0xFFA726, "Bão tuyết sắp ập tới! Chạy vào vòng lửa ấm!", ParticleTypes.SNOWFLAKE, null, p -> {
			t.danh(p, 11, true);
			p.setTicksFrozen(p.getTicksRequiredToFreeze() + 120);
			hieu(t, p, MobEffects.SLOWNESS, 60, 1);
			Ve.am(t.w, p.position(), SoundEvents.PLAYER_HURT_FREEZE, 1, 0.7);
		}, p -> p.setTicksFrozen(0));
	}

	static Chieu.Dien cocBang(Tran t) {
		Vec3 a = t.boss.position();
		List<Chieu.Dien> ds = new ArrayList<>();
		for (Vec3 h : Mau.quat(t, t.gd >= 2 ? 1 : 0, 25)) ds.add(Mau.hangNo(t, a, h.horizontal().normalize(), 7, 2.1, 1.5, 18, 3, 0x80DEEA, c -> {
			t.vat(Ve.khoi(t.w, "blue_ice", c.add(0, -0.3, 0), 0.9), 20);
			t.vat(Ve.khoi(t.w, "packed_ice", c.add(0, 0.6, 0), 0.6), 20);
			Ve.hat(t.w, vun(Blocks.ICE), c.add(0, 0.8, 0), 14, 0.5, 0.1);
			Ve.vo(t.w, c, Blocks.GLASS, 1, 0.8);
		}, p -> {
			t.danh(p, 10, false);
			Tran.day(p, new Vec3(0, 0.55, 0));
		}));
		return Mau.noi(ds, 1);
	}

	static Chieu.Dien cauBang(Tran t) {
		return Mau.banLoat(t, () -> Mau.quat(t, 3, 11), 20, 0.8, 26, 0xB3E5FC, hinhMon(t, "ice_ball", 1.6), 0.4, ParticleTypes.SNOWFLAKE,
			() -> Ve.am(t.w, t.bung(), SoundEvents.FROSTBITE_THROW, 2, 0.7), p -> {
				if (t.danh(p, 8, false)) p.setTicksFrozen(Math.max(p.getTicksFrozen(), 200));
			}, null);
	}

	static Chieu.Dien dongBang(Tran t) {
		return Mau.vongNo(t, Mau.chan(t, 0, 0), 2, 22, 0x4FC3F7, c -> {
			t.vat(Ve.khoi(t.w, "ice", c, 2.2), 30);
			Ve.vo(t.w, c, Blocks.GLASS, 2, 0.5);
		}, p -> {
			if (!t.danh(p, 7, true)) return;
			hieu(t, p, MobEffects.SLOWNESS, 32, 6);
			p.setTicksFrozen(p.getTicksRequiredToFreeze() + 60);
		});
	}

	static Chieu.Dien quanTuyet(Tran t) {
		return Mau.goi(t, so(t, 3), 24, 0xE1F5FE, (i, c) -> t.goi(EntityTypes.FROSTBITE, "Lính Tuyết", c, 28, 6, 700, false, m -> cam(m, EquipmentSlot.HEAD, Items.IRON_HELMET), null));
	}

	// ---------- 7. Lôi Vũ Thiên Điểu ----------
	private static void set(Tran t, Vec3 c) {
		var b = EntityTypes.LIGHTNING_BOLT.create(t.w, EntitySpawnReason.EVENT);
		if (b == null) return;
		b.setVisualOnly(true); // không đốt, không gây sát thương
		b.snapTo(c.x, c.y + 0.6, c.z); // nhấc lên khỏi mặt khối để không cạo gỉ đồng hay kích cột thu lôi
		t.w.addFreshEntity(b);
	}

	static Chieu.Dien thienLoi(Tran t) {
		return Mau.vongNo(t, Mau.chan(t, 2, 6), 2.2, 24, 0xFFF176, c -> {
			set(t, c);
			Ve.hat(t.w, ParticleTypes.ELECTRIC_SPARK, c.add(0, 0.8, 0), 30, 1, 0.3);
		}, p -> t.danh(p, 11, true));
	}

	static Chieu.Dien boNhao(Tran t) {
		Chieu.Dien d = Mau.lao(t, 1, 26, 2.2, 22, 1.25, 0xFFEE58, ParticleTypes.ELECTRIC_SPARK, p -> t.danh(p, 14, false), null);
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (d.tick(i)) return true;
				t.choang(110, "Thiên Điểu cắm đầu xuống đất! Xông vào!");
				return false;
			}
		};
	}

	static Chieu.Dien cuongPhong(Tran t) {
		return i -> {
			Vec3 c = t.boss.position();
			if (i < 26) {
				if (i % 4 == 0) for (ServerPlayer p : t.gan) Ve.vong(t.w, ParticleTypes.CLOUD, p.position(), 2.6 - 0.08 * i);
				if (i % 8 == 0) Ve.am(t.w, c, SoundEvents.ENDER_DRAGON_FLAP, 3, 0.6 + i * 0.02);
				return true;
			}
			Ve.am(t.w, c, SoundEvents.BREEZE_WIND_CHARGE_BURST, 3, 0.6);
			for (ServerPlayer p : t.gan) {
				Ve.hat(t.w, ParticleTypes.GUST, p.position().add(0, 0.5, 0), 3, 0.6, 0);
				if (p.isShiftKeyDown()) { // ngồi thụp xuống thì bám được đất
					p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Bạn bám chặt xuống đất!").withColor(0xA5D6A7));
					continue;
				}
				t.danh(p, 6, false);
				Tran.day(p, Mau.huong(c, p.position()).scale(1.1).add(0, 0.95, 0));
			}
			return false;
		};
	}

	static Chieu.Dien luoiDien(Tran t) {
		return Mau.tiaThang(t, () -> {
			List<Vec3[]> v = new ArrayList<>();
			for (ServerPlayer p : t.gan) {
				if (v.size() >= 8) break;
				Vec3 c = Mau.nen(t, p.position());
				double g = t.rnd.nextDouble() * 180;
				for (int k = 0; k < 2; k++) {
					Vec3 h = Vec3.directionFromRotation(0, (float) (g + 90 * k));
					v.add(new Vec3[] {c.subtract(h.scale(9)), h});
				}
			}
			return v;
		}, 18, 0.8, 24, 0xFFFF8D, ParticleTypes.ELECTRIC_SPARK, () -> Ve.am(t.w, t.boss.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 3, 1.3), p -> t.danh(p, 12, true));
	}

	static Chieu.Dien matBao(Tran t) {
		Vec3 troi = Vec3.directionFromRotation(0, t.rnd.nextFloat() * 360).scale(0.09);
		return Mau.anToan(t, 1, 3.6, 56, 100, 20, 0x81D4FA, "Trốn vào mắt bão và đi theo nó!", ParticleTypes.CLOUD, troi, p -> {
			set(t, p.position());
			t.danh(p, 8, true);
		}, p -> {});
	}

	// ---------- 8. Hải Vương Đáy Vực ----------
	static Chieu.Dien laoDinhBa(Tran t) {
		return Mau.banLoat(t, () -> {
			List<Vec3> v = new ArrayList<>();
			for (ServerPlayer p : t.gan) if (v.size() < 5) v.add(p.position().add(0, 0.9, 0).subtract(t.bung()).normalize());
			if (t.gd >= 2) v.addAll(Mau.quat(t, 1, 14));
			return v;
		}, 20, 1.05, 30, 0x26C6DA, hinhMon(t, "trident", 1.5), 0.4, ParticleTypes.BUBBLE, () -> Ve.am(t.w, t.bung(), SoundEvents.TRIDENT_THROW, 2, 0.6), p -> t.danh(p, 12, false), null);
	}

	static Chieu.Dien xoayNuoc(Tran t) {
		return Mau.hut(t, () -> t.bung(), 13, 24, 55, 0.2, 4.2, 0x00ACC1, ParticleTypes.BUBBLE, c -> {
			Ve.hat(t.w, ParticleTypes.EXPLOSION, c, 6, 1.6, 0);
			Ve.am(t.w, c, SoundEvents.TRIDENT_RIPTIDE_3, 3, 0.6);
		}, p -> {
			t.danh(p, 13, false);
			Tran.day(p, p.position().subtract(t.boss.position()).normalize().scale(1.1));
		});
	}

	static Chieu.Dien thuyAp(Tran t) {
		return Mau.anToan(t, Math.max(2, (t.gan.size() + 1) / 2), 2.8, 64, 1, 5, 0x80D8FF, "Áp suất đang dồn lại! Chui vào bong bóng khí!", ParticleTypes.BUBBLE, null, p -> {
			t.danh(p, 13, true);
			hieu(t, p, MobEffects.MINING_FATIGUE, 80, 0);
		}, p -> p.setAirSupply(p.getMaxAirSupply()));
	}

	static Chieu.Dien canVeSanHo(Tran t) {
		return Mau.goi(t, so(t, 2), 24, 0x4DB6AC, (i, c) -> t.goi(EntityTypes.GUARDIAN, "Cận Vệ San Hô", c.add(0, 1, 0), 24, 5, 600, false, m -> {}, null));
	}

	static Chieu.Dien kinhNo(Tran t) {
		return Mau.lao(t, 4, 15, 1.8, 18, 1.05, 0x00E5FF, ParticleTypes.BUBBLE, p -> t.danh(p, 13, false), null);
	}

	// ---------- 9. Thạch Vệ Tháp Cổ ----------
	static Chieu.Dien chanDia(Tran t) {
		List<Chieu.Dien> ds = new ArrayList<>();
		for (int i = 0; i < (t.gd >= 2 ? 3 : 2); i++) ds.add(Mau.song(t, () -> t.boss.position(), 12, 22, 0.55, 0xBA68C8, vun(Blocks.PURPUR_BLOCK), p -> {
			t.danh(p, 12, false);
			Tran.day(p, new Vec3(0, 0.5, 0));
		}));
		return Mau.noi(ds, 18);
	}

	static Chieu.Dien muaTinhThe(Tran t) {
		List<Vec3> c = Mau.chan(t, 3, 7);
		return keoTheo(t, Mau.vongNo(t, c, 1.9, 24, 0xCE93D8, x -> {
			Ve.hat(t.w, vun(Blocks.AMETHYST_BLOCK), x.add(0, 0.4, 0), 25, 0.8, 0.4, 0.8, 0.1);
			Ve.vo(t.w, x, Blocks.AMETHYST_CLUSTER, 2, 0.6);
		}, p -> t.danh(p, 12, true)), vatRoi(t, c, "amethyst_cluster", 1.9, 24));
	}

	static Chieu.Dien khienPhan(Tran t) {
		return new Chieu.Dien() {
			private final int bao = Mau.bao(t, 20);

			@Override
			public boolean tick(int i) {
				if (i == 0) for (ServerPlayer p : t.gan) p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Khiên phản chiếu! Dừng tay, đánh là đau mình!").withColor(0xE1BEE7));
				if (i % 4 == 0) Ve.vong(t.w, i < bao ? Ve.bui(0xE1BEE7, 1.5) : ParticleTypes.END_ROD, t.boss.position().add(0, 0.3 + (i % 12) * 0.2, 0), 2.4);
				if (i < bao) {
					if (i % 5 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 3, 0.6 + i * 0.04);
					return true;
				}
				if (i == bao) t.phanDon(80);
				return i < bao + 80;
			}

			@Override
			public void dut() {
				t.phanDon(0);
			}
		};
	}

	static Chieu.Dien quangTru(Tran t) {
		return Mau.tiaXoay(t, 4, 13, 26, 90, 2.4, 0xEA80FC, ParticleTypes.END_ROD, p -> t.danh(p, 11, true));
	}

	static Chieu.Dien nemDa(Tran t) {
		return i -> {
			Vec3 a = t.dinh();
			if (i < 22) {
				if (i % 3 == 0) Ve.hat(t.w, vun(Blocks.PURPUR_BLOCK), a.add(0, 0.6, 0), 10, 0.5, 0.1);
				if (i == 0) Ve.am(t.w, a, SoundEvents.IRON_GOLEM_REPAIR, 2, 0.5);
				return true;
			}
			t.vungTay();
			List<Mau.Dan> ds = new ArrayList<>();
			for (ServerPlayer p : t.gan) if (ds.size() < 4) ds.add(new Mau.Dan(a, p.position().subtract(a).normalize().scale(0.36), t.vatBao(Ve.khoi(t.w, "purpur_pillar", a, 1.3), 90), p, 86));
			t.nen(Mau.bay(t, ds, 0.6, ParticleTypes.PORTAL, p -> {}, c -> {
				Ve.hat(t.w, vun(Blocks.PURPUR_BLOCK), c, 40, 1, 0.2);
				Ve.am(t.w, c, SoundEvents.GENERIC_EXPLODE, 1.5, 0.8);
				for (ServerPlayer p : t.gan) if (p.position().add(0, 1, 0).distanceTo(c) < 2.9) {
					t.danh(p, 14, false);
					Tran.day(p, new Vec3(0, 0.45, 0));
				}
			}));
			return false;
		};
	}

	// ---------- 10. Kẻ Nuốt Ánh Sáng ----------
	static Chieu.Dien songAm(Tran t) {
		return Mau.tiaThang(t, () -> {
			List<Vec3[]> v = new ArrayList<>();
			Vec3 a = t.boss.position();
			for (Vec3 h : Mau.quat(t, t.gd >= 2 ? 1 : 0, 28)) v.add(new Vec3[] {a, h.horizontal().normalize()});
			if (t.boss != null) t.w.broadcastEntityEvent(t.boss, (byte) 62);
			Ve.am(t.w, a, SoundEvents.WARDEN_SONIC_CHARGE, 3, 1);
			return v;
		}, 22, 1.4, 32, 0x00BFA5, ParticleTypes.SONIC_BOOM, () -> Ve.am(t.w, t.bung(), SoundEvents.WARDEN_SONIC_BOOM, 3, 1), p -> {
			t.danh(p, 15, true);
			Tran.day(p, Mau.huong(t.boss.position(), p.position()).scale(0.9).add(0, 0.35, 0));
		});
	}

	static Chieu.Dien thetCam(Tran t) {
		return Mau.dungYen(t, 44, 34, "ĐỨNG YÊN! Nó săn thứ gì cử động", p -> {
			Ve.duong(t.w, ParticleTypes.SCULK_SOUL, t.dinh(), p.position().add(0, 1, 0), 0.6);
			Ve.am(t.w, p.position(), SoundEvents.WARDEN_ATTACK_IMPACT, 2, 0.8);
			t.danh(p, 14, true);
		});
	}

	static Chieu.Dien nuotSang(Tran t) {
		return new Chieu.Dien() {
			private Vec3 h;
			private final int bao = Mau.bao(t, 20);

			@Override
			public boolean tick(int i) {
				if (i == 0) {
					t.an(true);
					Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_DIG, 2, 1.2);
					for (ServerPlayer p : t.gan) hieu(t, p, MobEffects.DARKNESS, 90, 0);
				}
				if (t.muc == null) {
					t.an(false);
					return false;
				}
				if (i < 34) {
					if (i % 8 == 0) Ve.am(t.w, Mau.quanh(t, t.muc.position(), 3, 6), SoundEvents.WARDEN_STEP, 2, 0.7);
					return true;
				}
				if (i == 34) {
					// hiện ra sau lưng mục tiêu
					Vec3 c = null;
					for (int k = 0; k < 16 && c == null; k++) {
						Vec3 x = Ve.tren(t.w, t.muc.position().subtract(Vec3.directionFromRotation(0, t.muc.getYRot() + (k % 2 == 0 ? k : -k) * 12).scale(3.2)));
						if (Math.abs(x.y - t.muc.getY()) < 2.5 && t.trong(x)) c = x;
					}
					if (c != null) t.boss.teleportTo(c.x, c.y, c.z);
					t.an(false);
					h = Mau.huong(t.boss.position(), t.muc.position());
					Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_EMERGE, 2, 1.8);
					t.vatBao(Ve.dai(t.w, t.boss.position(), Ve.yaw(h), 6, 5, 0x1DE9B6), bao);
				}
				Vec3 a = t.boss.position();
				t.nhinVe(a.add(h));
				if (i < 34 + bao) {
					if (i % 4 == 0) Ve.hat(t.w, ParticleTypes.SCULK_SOUL, a.add(h.scale(3)).add(0, 1, 0), 12, 1.6, 0.02);
					return true;
				}
				t.vungTay();
				Ve.am(t.w, a, SoundEvents.WARDEN_ATTACK_IMPACT, 3, 0.7);
				for (int k = 1; k < 5; k++) Ve.hat(t.w, ParticleTypes.SWEEP_ATTACK, a.add(h.scale(k * 1.3)).add(0, 1.2, 0), 4, 0.8 * k * 0.5, 0);
				for (ServerPlayer p : t.trong(a, 6)) {
					Vec3 v = p.position().subtract(a).horizontal();
					if (v.length() < 1 || v.normalize().dot(h) > 0.45) t.danh(p, 16, false);
				}
				return false;
			}

			@Override
			public void dut() {
				t.an(false);
			}
		};
	}

	static Chieu.Dien xucTu(Tran t) {
		List<Chieu.Dien> ds = new ArrayList<>();
		double g = t.muc == null ? 0 : Ve.yaw(Mau.huong(t.boss.position(), t.muc.position())); // một tua luôn nhắm thẳng mục tiêu
		for (int k = 0; k < 6; k++) ds.add(Mau.hangNo(t, t.boss.position(), Vec3.directionFromRotation(0, (float) (g + k * 60)), 6, 2.2, 1.5, 20, 6, 0x00897B, c -> {
			t.vat(Ve.khoi(t.w, "sculk_catalyst", c.add(0, -0.2, 0), 0.9), 14);
			Ve.hat(t.w, ParticleTypes.SCULK_SOUL, c.add(0, 0.6, 0), 8, 0.4, 0.05);
			Ve.vo(t.w, c, Blocks.SCULK, 1, 0.6);
		}, p -> {
			t.danh(p, 12, true);
			Tran.day(p, new Vec3(0, 0.6, 0));
		}));
		return Mau.noi(ds, 0);
	}

	static Chieu.Dien vucTham(Tran t) {
		return Mau.hut(t, () -> t.boss.position(), 14, 26, 55, 0.2, 4.6, 0x004D40, ParticleTypes.SCULK_SOUL, c -> {
			Ve.hat(t.w, ParticleTypes.SONIC_BOOM, c.add(0, 1, 0), 3, 1.5, 0);
			Ve.am(t.w, c, SoundEvents.WARDEN_ROAR, 3, 0.8);
		}, p -> {
			t.danh(p, 17, true);
			hieu(t, p, MobEffects.DARKNESS, 60, 0);
		});
	}

	// ---------- 11. Diêm Vương Hoả Ngục ----------
	private static Chieu.Dien cotLuaMot(Tran t, ServerPlayer p) {
		return new Chieu.Dien() {
			private Chieu.Dien d;

			@Override
			public boolean tick(int i) {
				if (i == 0 && !t.trongTran(p)) return false; // giữ sẵn từ mấy giây trước, giờ có thể đã đi nơi khác
				if (i == 0) d = Mau.vongNo(t, List.of(Mau.nen(t, p.position())), 1.9, 20, 0xFF3D00, c -> {
					for (int y = 0; y < 6; y++) Ve.hat(t.w, ParticleTypes.FLAME, c.add(0, y * 0.8, 0), 10, 0.5, 0.02);
					Ve.hat(t.w, ParticleTypes.LAVA, c, 8, 0.6, 0);
					Ve.am(t.w, c, SoundEvents.BLAZE_SHOOT, 1.5, 0.6);
				}, x -> {
					if (t.danh(x, 13, false)) x.igniteForSeconds(4);
				});
				return d.tick(i);
			}
		};
	}

	static Chieu.Dien cotLua(Tran t) {
		List<Chieu.Dien> ds = new ArrayList<>();
		for (int k = 0; k < 5; k++) for (ServerPlayer p : t.gan) if (ds.size() < 25) ds.add(cotLuaMot(t, p));
		int n = Math.max(1, Math.min(t.gan.size(), 5));
		return Mau.noi(ds, Math.max(1, 12 / n));
	}

	static Chieu.Dien xichHon(Tran t) {
		ServerPlayer xa = t.gan.stream().max(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(t.boss))).orElse(null);
		int bao = Mau.bao(t, 18);
		return i -> {
			if (xa == null || !t.trongTran(xa)) return false;
			Vec3 a = t.bung();
			if (i < 24) {
				if (i % 3 == 0) Ve.duong(t.w, ParticleTypes.SOUL_FIRE_FLAME, a, xa.position().add(0, 1, 0), 0.8);
				if (i % 6 == 0) Ve.vo(t.w, xa.position(), Blocks.IRON_BARS, 1.5, 0.5 + i * 0.03);
				return true;
			}
			if (i < 40) {
				Vec3 v = t.boss.position().subtract(xa.position());
				if (i == 24) {
					Ve.vo(t.w, xa.position(), Blocks.IRON_BARS, 2, 0.6);
					t.danh(xa, 6, true);
				}
				if (i % 3 == 0 && v.length() > 3) Tran.day(xa, v.normalize().scale(Math.min(1.3, 0.2 + v.length() * 0.09)).add(0, 0.12, 0));
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(0x00B0FF, 2), t.boss.position(), 4.5);
				return true;
			}
			if (i < 40 + bao) { // kéo lại gần xong là chém quanh mình, còn gần một giây để chạy ra
				if (i == 40) Ve.tranPhap(t, t.boss.position(), 4.5, 0x00B0FF, bao);
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(0x00B0FF, 2), t.boss.position(), 4.5);
				return true;
			}
			t.vungTay();
			Ve.am(t.w, a, SoundEvents.WITHER_SHOOT, 2, 0.6);
			for (int k = 0; k < 10; k++) Ve.hat(t.w, ParticleTypes.SWEEP_ATTACK, t.boss.position().add(Math.cos(k * 0.63) * 3.2, 1.2, Math.sin(k * 0.63) * 3.2), 1, 0, 0);
			for (ServerPlayer p : t.trong(t.boss.position(), 4.5)) t.danh(p, 17, false);
			return false;
		};
	}

	static Chieu.Dien phanXet(Tran t) {
		return Mau.anToan(t, Math.max(2, (t.gan.size() + 1) / 2), 2.4, 62, 1, 5, 0x18FFFF, "PHÁN XÉT! Đứng vào vòng lửa xanh!", ParticleTypes.FLAME, null, p -> {
			t.danh(p, 17, true);
			p.igniteForSeconds(5);
			Ve.am(t.w, p.position(), SoundEvents.WITHER_BREAK_BLOCK, 1, 0.7);
		}, p -> p.clearFire());
	}

	static Chieu.Dien thienThach(Tran t) {
		List<Vec3> c = Mau.chan(t, 1, 7);
		return keoTheo(t, Mau.vongNo(t, c, 3.4, 32, 0xFF6F00, x -> {
			Ve.hat(t.w, ParticleTypes.EXPLOSION, x.add(0, 0.6, 0), 5, 1.3, 0);
			Ve.am(t.w, x, SoundEvents.GENERIC_EXPLODE, 2, 0.6);
			t.nen(Mau.vung(t, List.of(x), 2.2, 16, 70, 14, 0xFF3D00, ParticleTypes.FLAME, p -> {
				if (t.danh(p, 5, true)) p.igniteForSeconds(2);
			}));
		}, p -> t.danh(p, 16, false)), vatRoi(t, c, "magma_block", 2.6, 32));
	}

	static Chieu.Dien phanQuan(Tran t) {
		return Mau.goi(t, 2, 26, 0xFFD740, (i, c) -> {
			if (i == 0) t.noi("Phán quan đâu, đóng dấu cho ta!");
			t.goi(EntityTypes.WITHER_SKELETON, i == 0 ? "Phán Quan Trái" : "Phán Quan Phải", c, 45 + 15 * (t.gan.size() - 1), 8, 420, true, m -> {
				Tran.dat(m, Attributes.SCALE, 1.15);
				cam(m, EquipmentSlot.MAINHAND, Items.IRON_SWORD);
				cam(m, EquipmentSlot.HEAD, Items.GOLDEN_HELMET);
			}, null);
		});
	}

	// ---------- 12. Chúa Tể Hư Không ----------
	static Chieu.Dien hoDen(Tran t) {
		return Mau.hut(t, () -> Mau.nen(t, t.muc == null ? t.boss.position() : Mau.quanh(t, t.muc.position(), 2, 5)), 13, 26, 60, 0.21, 4.4, 0x7C4DFF, ParticleTypes.REVERSE_PORTAL, c -> {
			Ve.hat(t.w, ParticleTypes.EXPLOSION_EMITTER, c.add(0, 1, 0), 1, 0, 0);
			Ve.hat(t.w, ParticleTypes.REVERSE_PORTAL, c.add(0, 1, 0), 120, 0.5, 0.6);
			Ve.am(t.w, c, SoundEvents.GENERIC_EXPLODE, 3, 0.5);
		}, p -> t.danh(p, 18, true));
	}

	static Chieu.Dien xeKhong(Tran t) {
		List<Chieu.Dien> ds = new ArrayList<>();
		for (int dot = 0; dot < (t.gd >= 2 ? 3 : 2); dot++) ds.add(Mau.tiaThang(t, () -> {
			List<Vec3[]> v = new ArrayList<>();
			for (ServerPlayer p : t.gan) for (int k = 0; k < 2 && v.size() < 10; k++) {
				Vec3 h = Vec3.directionFromRotation(0, t.rnd.nextFloat() * 360);
				v.add(new Vec3[] {Mau.nen(t, p.position()).subtract(h.scale(10)), h});
			}
			return v;
		}, 20, 0.8, 22, 0xB388FF, ParticleTypes.REVERSE_PORTAL, () -> Ve.am(t.w, t.boss.position(), SoundEvents.ENDERMAN_SCREAM, 3, 0.7), p -> t.danh(p, 14, true)));
		return Mau.noi(ds, 24);
	}

	static Chieu.Dien daoTrongLuc(Tran t) {
		return Mau.vongNo(t, Mau.chan(t, 1, 5), 2.8, 26, 0xD500F9, c -> {
			Ve.hat(t.w, ParticleTypes.PORTAL, c.add(0, 1, 0), 50, 1.2, 0.8);
			Ve.am(t.w, c, SoundEvents.SHULKER_SHOOT, 2, 0.5);
		}, p -> {
			hieu(t, p, MobEffects.LEVITATION, 34, 3);
			t.nen(i -> {
				if (!t.trongTran(p)) return false;
				if (i < 34) return true;
				p.removeEffect(MobEffects.LEVITATION);
				Tran.day(p, new Vec3(0, -1.6, 0));
				Ve.am(t.w, p.position(), SoundEvents.MACE_SMASH_AIR, 2, 0.6);
				t.danh(p, 13, true);
				p.fallDistance = 0;
				return false;
			});
		});
	}

	static Chieu.Dien phanThan(Tran t) {
		return new Chieu.Dien() {
			private int chet;
			private float mau;
			private final List<Mob> bong = new ArrayList<>();

			@Override
			public boolean tick(int i) {
				if (i == 0) {
					Ve.am(t.w, t.boss.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 3, 0.6);
					for (ServerPlayer p : t.gan) p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Phân thân! Chỉ một kẻ là thật, đánh nhầm thì nổ").withColor(0xB388FF));
				}
				if (i < 18) {
					if (i % 3 == 0) Ve.hat(t.w, ParticleTypes.REVERSE_PORTAL, t.bung(), 30, 1, 0.2);
					return true;
				}
				if (i == 18) {
					mau = t.tyLeMau(); // so theo tỷ lệ: có người mới vào đánh thì máu boss tăng
					Vec3 giua = t.muc == null ? t.boss.position() : t.muc.position();
					List<Vec3> cho = new ArrayList<>();
					for (int k = 0; k < 40 && cho.size() < 4; k++) {
						Vec3 x = Mau.nen(t, Mau.quanh(t, giua, 5, 8));
						if (Math.abs(x.y - giua.y) < 3 && t.trong(x) && cho.stream().allMatch(y -> y.distanceTo(x) > 2.5)) cho.add(x);
					}
					if (cho.isEmpty()) return false;
					Vec3 that = cho.remove(t.rnd.nextInt(cho.size()));
					t.dich(that);
					t.boss.setCustomNameVisible(false);
					for (Vec3 c : cho) {
						Mob m = t.goi(EntityTypes.ENDERMAN, t.loai.ten, c, 1, 6, 200, false, x -> Tran.dat(x, Attributes.SCALE, t.loai.co), v -> {
							chet++;
							t.nen(Mau.vongNo(t, List.of(Mau.nen(t, v)), 2.8, 16, 0x651FFF, y -> {
								Ve.hat(t.w, ParticleTypes.EXPLOSION, y.add(0, 0.8, 0), 3, 0.8, 0);
								Ve.am(t.w, y, SoundEvents.GENERIC_EXPLODE, 1.5, 1.4);
							}, p -> t.danh(p, 10, true)));
						});
						if (m != null) bong.add(m);
					}
				}
				boolean timRa = t.tyLeMau() < mau - 0.0005f;
				if (i < 200 && !timRa && chet < bong.size()) return true;
				dut();
				if (timRa) t.choang(50, "Tìm ra rồi! Hư Không khựng lại!");
				return false;
			}

			@Override
			public void dut() {
				for (Mob m : bong) if (Tran.conSong(m)) DqBoss.bien(m);
				bong.clear();
				if (t.boss != null) t.boss.setCustomNameVisible(true);
			}
		};
	}

	static Chieu.Dien supDo(Tran t) {
		Vec3 troi = Vec3.directionFromRotation(0, t.rnd.nextFloat() * 360).scale(0.07);
		return Mau.anToan(t, Math.max(1, t.gan.size() / 2), 3.4, 60, 120, 20, 0xFFFFFF, "Hư không đang sụp! Bám theo vòng sáng!", ParticleTypes.REVERSE_PORTAL, troi, p -> {
			t.danh(p, 9, true);
			Ve.hat(t.w, ParticleTypes.SCULK_SOUL, p.position().add(0, 1, 0), 10, 0.4, 0.02);
		}, p -> {});
	}

	// ---------- Hiệu ứng quanh thân ----------
	static void khi(Tran t, ParticleOptions p, int moi) {
		if (t.tuoi % moi == 0 && !t.dangAn()) Ve.hat(t.w, p, t.bung(), 3, t.boss.getBbWidth() * 0.5, t.boss.getBbHeight() * 0.3, t.boss.getBbWidth() * 0.5, 0.01);
	}
}
