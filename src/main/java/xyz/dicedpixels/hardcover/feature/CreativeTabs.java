package xyz.dicedpixels.hardcover.feature;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.screen.recipebook.RecipeResultCollection;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroup.Type;
import net.minecraft.item.ItemGroups;
import net.minecraft.recipe.book.RecipeBookCategory;
import net.minecraft.recipe.display.SlotDisplayContexts;
import net.minecraft.registry.Registries;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.text.Text;
import net.minecraft.world.World;

import xyz.dicedpixels.hardcover.contract.ItemGroupProvider;

public final class CreativeTabs {
    private static final Map<CreativeTabsCategory, List<RecipeResultCollection>> categoryRecipeResultMap = new HashMap<>();
    private static final Map<ItemGroup, CreativeTabsCategory> itemGroupCategoryMap = new HashMap<>();
    private static boolean craftingScreen;

    public static Collection<CreativeTabsCategory> getItemGroupCategories() {
        var list = new ArrayList<>(itemGroupCategoryMap.values());

        // sort by name
//        list.sort(Comparator.comparing(category -> {
//            if (category.itemGroup.getType() == Type.SEARCH) return "";  // make sure the search tab comes first
//            return category.getName().getString();
//        }));
        // sort by tab order
        Class<?> cls = ItemGroup.class;
        Field _pageField = null;
        try {
            //noinspection JavaReflectionMemberAccess
            _pageField = cls.getDeclaredField("page");
            _pageField.setAccessible(true);
        } catch (NoSuchFieldException e) {
            log.error("Page field not found:", e);
        }
        final Field pageField = _pageField;

        list.sort(Comparator.comparing(category -> category, (leftCat, rightCat) -> {
            var leftGroup = leftCat.itemGroup;
            var rightGroup = rightCat.itemGroup;
            if (leftGroup.getType() != rightGroup.getType()) {
                if (leftGroup.getType() == Type.SEARCH) return -1;
                if (rightGroup.getType() == Type.SEARCH) return 1;
            }

            try {
                var leftPage = (int) pageField.get(leftGroup);
                var rightPage = (int) pageField.get(rightGroup);
                if (leftPage != rightPage) {
                    return leftPage - rightPage;
                }
            } catch (NullPointerException | IllegalAccessException e) {
                // log.error("Couldn't get page:", e);
                // pass
            }

            if (leftGroup.getRow() != rightGroup.getRow()) {
                if (leftGroup.getRow() == ItemGroup.Row.TOP) return -1;
                if (rightGroup.getRow() == ItemGroup.Row.TOP) return 1;
            }
            return leftGroup.getColumn() - rightGroup.getColumn();
        }));

        return list;
    }

    public static List<RecipeResultCollection> getResultsForCategory(CreativeTabsCategory category) {
        return categoryRecipeResultMap.getOrDefault(category, List.of());
    }

    public static void groupOrderedResults(World world, List<RecipeResultCollection> orderedResults) {
        categoryRecipeResultMap.clear();
        itemGroupCategoryMap.clear();
        ItemGroups.updateDisplayContext(FeatureFlags.FEATURE_MANAGER.getFeatureSet(), false, world.getRegistryManager());

        var context = SlotDisplayContexts.createParameters(world);
        ItemGroup searchGroup = null;

        for (var entry : Registries.ITEM_GROUP.getEntrySet()) {
            if (entry.getKey() == ItemGroups.OPERATOR) {
                continue;
            }

            var group = entry.getValue();

            if (group.getType() == Type.SEARCH) {
                itemGroupCategoryMap.put(group, CreativeTabsCategory.of(group));
                searchGroup = group;
            } else if (group.getType() == Type.CATEGORY) {
                itemGroupCategoryMap.put(group, CreativeTabsCategory.of(group));

                for (var item : group.getSearchTabStacks()) {
                    ((ItemGroupProvider) item.getItem()).hardcover$setItemGroup(group);
                }
            }
        }

        for (var resultCollection : orderedResults) {
            var item = resultCollection.getAllRecipes().getFirst().getStacks(context).getFirst().getItem();
            var group = ((ItemGroupProvider) item).hardcover$getItemGroup();

            categoryRecipeResultMap.computeIfAbsent(itemGroupCategoryMap.get(group), key -> new ArrayList<>()).add(resultCollection);
            categoryRecipeResultMap.computeIfAbsent(itemGroupCategoryMap.get(searchGroup), key -> new ArrayList<>()).add(resultCollection);
        }
    }

    public static boolean isCraftingScreen() {
        return craftingScreen;
    }

    public static void setCraftingScreen(boolean craftingScreen) {
        CreativeTabs.craftingScreen = craftingScreen;
    }

    public static class CreativeTabsCategory extends RecipeBookCategory {
        private final ItemGroup itemGroup;

        private CreativeTabsCategory(ItemGroup itemGroup) {
            this.itemGroup = itemGroup;
        }

        public static CreativeTabsCategory of(ItemGroup itemGroup) {
            return new CreativeTabsCategory(itemGroup);
        }

        public Item getIconItem() {
            return itemGroup.getIcon().getItem();
        }

        public Text getName() {
            return itemGroup.getDisplayName();
        }
    }
}
