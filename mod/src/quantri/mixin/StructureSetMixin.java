package quantri.mixin;

import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Từ 26.4 công trình được tính song song trên nhiều luồng; mod nào không an toàn đa luồng thì thỉnh thoảng ném lỗi. Minecraft nuốt lỗi đó,
 * để chunk trống, chunk bên cạnh hỏng theo và luồng chính chờ mãi (server treo 60 giây rồi bị tắt). Ở đây: thử lại, vẫn lỗi thì bỏ công trình đó.
 * Công trình 2.0 mọc ở chỗ quá dốc, không đi bộ vào cửa được, thì cũng trả null để game bốc cái khác; đó không phải lỗi nên không báo LoiCongTrinh.
 */
@Mixin(StructureSet.class)
abstract class StructureSetMixin {
	@Unique private static final Logger quantri$log = LoggerFactory.getLogger("QuanTri");

	@Redirect(method = "tryGenerateStructure", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/Structure;generate(Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/core/HolderGetter$Provider;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/biome/BiomeSource;Lnet/minecraft/world/level/biome/Climate$Sampler;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;JLnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/LevelHeightAccessor;Ljava/util/function/Predicate;)Lnet/minecraft/world/level/levelgen/structure/StructureStart;"))
	private static StructureStart quantri$guard(Structure structure, Holder<Structure> holder, ResourceKey<Level> dimension, HolderGetter.Provider registries,
			ChunkGenerator generator, BiomeSource biomes, Climate.Sampler sampler, RandomState random, StructureTemplateManager templates, long seed,
			ChunkPos pos, LevelHeightAccessor height, Predicate<Holder<Biome>> valid) {
		for (int i = 1; ; i++) {
			try {
				StructureStart st = structure.generate(holder, dimension, registries, generator, biomes, sampler, random, templates, seed, pos, height, valid);
				return st == null || dq2congtrinh.DiaHinh.hop(holder, st, generator, height, random) ? st : null;
			} catch (RuntimeException e) {
				quantri$log.error("Cong trinh {} loi tai chunk {} {} (lan {})", holder.getRegisteredName(), pos, dimension.identifier(), i, e);
				if (i == 3) {
					quantri.LoiCongTrinh.bao();
					return null;
				}
			}
		}
	}
}
