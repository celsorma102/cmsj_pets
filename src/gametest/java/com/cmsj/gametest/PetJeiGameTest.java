package com.cmsj.gametest;

import com.cmsj.client.jei.PetProduction;
import com.cmsj.client.jei.PetProductionCategory;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Items;

import java.util.List;

/** With JEI installed: every sustenance pet has its page in the "pet production" category. */
public class PetJeiGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext ignored = context.worldBuilder().create()) {
			context.waitFor(client -> JeiProbe.runtime != null, 1200);
			context.runOnClient(client -> {
				List<PetProduction> recipes = JeiProbe.runtime.getRecipeManager().createRecipeLookup(PetProductionCategory.TYPE).get().toList();
				boolean cow = recipes.stream().anyMatch(r -> r.type() == EntityTypes.COW && r.common().is(Items.LEATHER));
				if (recipes.size() != 17 || !cow) {
					throw new AssertionError("expected a production entry per sustenance pet, got " + recipes.size());
				}
				JeiProbe.runtime.getRecipesGui().showTypes(List.of(PetProductionCategory.TYPE));
			});
			context.waitTicks(20);
			context.takeScreenshot("jei_production");
			context.runOnClient(client -> client.gui.setScreen(null));
		}
	}
}
