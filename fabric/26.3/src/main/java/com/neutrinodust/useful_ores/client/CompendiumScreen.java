package com.neutrinodust.useful_ores.client;

import com.neutrinodust.useful_ores.compendium.CompendiumData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CompendiumScreen extends Screen {

   private static final Pattern LINK_PATTERN = Pattern.compile("\\[([^\\]]+)]\\(([^/]+)/([^)]+)\\)");
   private static final Pattern ARMOR_DEF_PATTERN = Pattern.compile("Defense:\\s*helmet\\s+(\\d+),\\s*chestplate\\s+(\\d+),\\s*leggings\\s+(\\d+),\\s*boots\\s+(\\d+)", Pattern.CASE_INSENSITIVE);
   private static final Pattern ARMOR_DUR_PATTERN = Pattern.compile("Durability:\\s*helmet\\s+(\\d+),\\s*chestplate\\s+(\\d+),\\s*leggings\\s+(\\d+),\\s*boots\\s+(\\d+)", Pattern.CASE_INSENSITIVE);
   private static final Pattern ARMOR_META_PATTERN = Pattern.compile("Enchantability\\s+(\\d+),\\s*toughness\\s+(\\d+(?:\\.\\d+)?),\\s*knockback resistance\\s+(\\d+)%", Pattern.CASE_INSENSITIVE);
   private static final Pattern TOOL_MAT_PATTERN = Pattern.compile("durability\\s+(\\d+),\\s*mining speed\\s+(\\d+(?:\\.\\d+)?),\\s*(?:damage bonus|attack damage)\\s*\\+?(\\d+(?:\\.\\d+)?),\\s*enchantability\\s+(\\d+)", Pattern.CASE_INSENSITIVE);
   private static final Pattern TOOL_STAT_PATTERN = Pattern.compile("(sword|pickaxe|axe|hoe|shovel)\\s+(\\d+(?:\\.\\d+)?)\\s*/\\s*(\\d+(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE);
   private static final Pattern Y_RANGE_PATTERN = Pattern.compile("Y\\s*(-?\\d+)\\s*(?:to|-)\\s*(-?\\d+)", Pattern.CASE_INSENSITIVE);
   private static final Pattern VEIN_PATTERN = Pattern.compile("Veins of\\s+(\\d+),\\s*(\\d+)\\s*per chunk", Pattern.CASE_INSENSITIVE);
   private static final Pattern TIER_PATTERN = Pattern.compile("Mining tier:\\s*([A-Za-z]+)", Pattern.CASE_INSENSITIVE);

   private static final Identifier BOOK_SPREAD_TEXTURE =
      Identifier.fromNamespaceAndPath("useful_ores", "textures/gui/compendium/book_spread.png");
   private static final Identifier BOOK_WIDGETS_TEXTURE =
      Identifier.fromNamespaceAndPath("useful_ores", "textures/gui/compendium/book_widgets.png");
   private static final Identifier BOOK_BREWING_TEXTURE =
      Identifier.fromNamespaceAndPath("useful_ores", "textures/gui/compendium/book_brewing.png");
   private static final Identifier BANNER_TEXTURE =
      Identifier.fromNamespaceAndPath("useful_ores", "textures/gui/compendium/mod_banner.png");

   private static final int SPREAD_TEX_W = 408;
   private static final int SPREAD_TEX_H = 252;
   private static final int WIDGETS_TEX_W = 256;
   private static final int WIDGETS_TEX_H = 128;
   private static final int BREW_TEX_W = 152;
   private static final int BREW_TEX_H = 104;
   private static final int BREW_BASE_H = 74;
   private static final int[] BUBBLE_STEPS = {0, 6, 11, 16, 20, 24, 29};

   private static final int INK_TITLE = 0xFF3A2110;
   private static final int INK_BODY = 0xFF3E2918;
   private static final int INK_MUTED = 0xFF7D6344;
   private static final int INK_LINK = 0xFF1F4E9E;
   private static final int INK_LINK_HOVER = 0xFF9E2B25;
   private static final int INK_BADGE = 0xFF6B4C24;
   private static final int CARD_BG = 0x48C9AD78;
   private static final int CARD_HOVER_BG = 0x80E8C678;
   private static final int CARD_BORDER = 0xFFB89A64;
   private static final int CARD_HOVER_BORDER = 0xFFD99A26;
   private static final int FRAME_GOLD = 0xFFB58C3D;
   private static final int FRAME_DARK = 0xFF6B4B1A;

   private static final String[] CHART_DIM_ICONS = {
      "minecraft:grass_block",
      "minecraft:netherrack",
      "minecraft:end_stone"
   };

   private static final String[] CHART_DIM_LABELS = {
      "Overworld",
      "The Nether",
      "The End"
   };

   private static final String BLAZE_POWDER = "minecraft:blaze_powder";
   private static final int BREW_CYCLE_MS = 1500;
   private static final int BANNER_NATIVE_W = 897;
   private static final int BANNER_NATIVE_H = 285;
   private static final int RECIPE_CELL = 18;
   private static final int OUTPUT_SLOT = 24;
   private static final int MAX_BOOKMARKS = 12;

   private static final List<Bookmark> SAVED_BOOKMARKS = new ArrayList<>();

   private record Bookmark(int chapter, int page, String title, String iconId) {}
   private record NavState(int chapter, int page, int spread, boolean bookmarks) {}
   private record HitBox(int x, int y, int w, int h, Runnable action) {
      boolean contains(double mx, double my) {
         return mx >= x && mx < x + w && my >= y && my < y + h;
      }
   }

   private record Word(String text, int linkChapter, int linkPage) {
      boolean isLink() {
         return linkChapter >= 0;
      }
   }

   private record Line(List<Word> words, boolean blank) {
      static Line of(List<Word> words) {
         return new Line(words, false);
      }
      static Line blankLine() {
         return new Line(List.of(), true);
      }
   }

   private record ArmorCardData(
      String material,
      int accentColor,
      int[] defense,
      int[] durability,
      int totalDefense,
      int enchantability,
      float toughness,
      int kbResist
   ) {}

   private record WeaponCardData(
      String material,
      int accentColor,
      int durability,
      float miningSpeed,
      float damageBonus,
      int enchantability,
      float[] damages,
      float[] speeds
   ) {}

   private record OreCardData(
      String material,
      int accentColor,
      String dimension,
      int yMin,
      int yMax,
      int veinSize,
      int veinsPerChunk,
      int durability,
      float miningSpeed,
      float attackDamage,
      String tier
   ) {}

   private record BookPage(
      boolean isFirstPage,
      ArmorCardData armorCard,
      WeaponCardData weaponCard,
      OreCardData oreCard,
      boolean pickaxeTable,
      String logicGateType,
      String fullIllustration,
      List<Line> lines,
      List<CompendiumData.Recipe> recipes
   ) {}

   private final Deque<NavState> history = new ArrayDeque<>();
   private final Map<String, int[]> itemToPage = new HashMap<>();
   private final List<HitBox> clickBoxes = new ArrayList<>();

   private List<BookPage> entryPages = List.of();
   private int chapterIndex = 0;
   private int pageIndex = 0;
   private int spreadIndex = 0;
   private int chartIndex = 0;
   private boolean chartFullscreen = false;
   private String fullscreenIllustration = null;
   private boolean viewingBookmarks = false;
   private boolean viewingSearch = false;
   private net.minecraft.client.gui.components.EditBox searchBox;
   private String searchQuery = "";
   private final List<SearchHit> searchResults = new ArrayList<>();
   private record SearchHit(int chapter, int page, String title, String chapterName, String iconId) {}

   private int bookX, bookY, bookW, bookH;
   private int leftX, rightX, pageW, pageTop, pageBottom, footerY;

   private long openTimeMs;
   private long flipTimeMs;
   private int flipDirection = 0;

   private ItemStack hoveredItemStack = ItemStack.EMPTY;
   private String hoveredUiTooltip = null;
   private int currentMouseX;
   private int currentMouseY;

   private record PotionPair(Holder<Potion> a, Holder<Potion> b) {}
   private record VialCycleFrame(List<ItemStack> bottleStacks, ItemStack outputStack) {}
   private static final List<PotionPair> VIAL_EXAMPLE_PAIRS = List.of(
      new PotionPair(Potions.FIRE_RESISTANCE, Potions.WATER_BREATHING),
      new PotionPair(Potions.STRENGTH, Potions.SWIFTNESS),
      new PotionPair(Potions.REGENERATION, Potions.HEALING)
   );

   private static ItemStack examplePotionStack(Holder<Potion> potion) {
      ItemStack stack = new ItemStack(Items.POTION);
      stack.set(DataComponents.POTION_CONTENTS, new PotionContents(potion));
      return stack;
   }

   private static ItemStack exampleMergedVialStack(Item vialItem, PotionPair pair) {
      List<MobEffectInstance> merged = new ArrayList<>();
      merged.addAll(pair.a().value().getEffects());
      merged.addAll(pair.b().value().getEffects());
      PotionContents contents = new PotionContents(Optional.empty(), Optional.empty(), merged, Optional.empty());
      ItemStack stack = new ItemStack(vialItem);
      stack.set(DataComponents.POTION_CONTENTS, contents);
      return stack;
   }

   public CompendiumScreen() {
      super(Component.translatable("item.useful_ores.useful_ores_compendium"));
   }

   public CompendiumScreen(int initialChapter, int initialPage) {
      super(Component.translatable("item.useful_ores.useful_ores_compendium"));
      this.chapterIndex = Math.max(0, Math.min(initialChapter, CompendiumData.CHAPTERS.size() - 1));
      CompendiumData.Chapter ch = CompendiumData.CHAPTERS.get(this.chapterIndex);
      this.pageIndex = Math.max(0, Math.min(initialPage, ch.pages.size() - 1));
      this.spreadIndex = 0;
      this.viewingBookmarks = false;
      this.viewingSearch = false;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   protected void init() {
      this.clearWidgets();
      openTimeMs = System.currentTimeMillis();
      buildItemLookup();
      computeBookBounds();
      this.searchBox = new net.minecraft.client.gui.components.EditBox(
         this.font, leftX + 2, pageTop + 26, Math.max(60, pageW - 4), 16,
         Component.translatable("compendium.ui.search")
      );
      this.searchBox.setMaxLength(64);
      this.searchBox.setValue(searchQuery);
      this.searchBox.setVisible(viewingSearch);
      this.searchBox.setFocused(viewingSearch);
      this.searchBox.setResponder(q -> {
         searchQuery = q == null ? "" : q;
         spreadIndex = 0;
         rebuildSearchResults();
      });
      this.addRenderableWidget(this.searchBox);
      if (viewingSearch) {
         rebuildSearchResults();
      }
      chapterIndex = Math.max(0, Math.min(chapterIndex, CompendiumData.CHAPTERS.size() - 1));
      if (!viewingBookmarks && !viewingSearch && pageIndex > 0) {
         CompendiumData.Page p = currentPage();
         if (p != null && p.gridEntries == null && (p.charts == null || p.charts.isEmpty())) {
            entryPages = buildEntryPages(p, pageW);
         }
      }
   }

   private void computeBookBounds() {
      int maxW = Math.max(300, this.width - 48);
      int maxH = Math.max(196, this.height - 24);
      bookW = Math.min(SPREAD_TEX_W, maxW);
      bookH = Math.min(SPREAD_TEX_H, maxH);
      if (bookW < SPREAD_TEX_W || bookH < SPREAD_TEX_H) {
         double scale = Math.min((double) maxW / SPREAD_TEX_W, (double) maxH / SPREAD_TEX_H);
         bookW = Math.max(300, (int) Math.round(SPREAD_TEX_W * scale));
         bookH = Math.max(196, (int) Math.round(SPREAD_TEX_H * scale));
      }
      bookX = (this.width - bookW) / 2 + 8;
      if (bookX + bookW > this.width - 6) {
         bookX = Math.max(26, this.width - bookW - 6);
      }
      bookY = (this.height - bookH) / 2;

      leftX = bookX + Math.max(18, bookW * 26 / SPREAD_TEX_W);
      rightX = bookX + Math.max(bookW / 2 + 10, bookW * 223 / SPREAD_TEX_W);
      pageW = Math.max(96, bookW * 158 / SPREAD_TEX_W);
      pageTop = bookY + Math.max(17, bookH * 23 / SPREAD_TEX_H);
      pageBottom = bookY + bookH - Math.max(32, bookH * 40 / SPREAD_TEX_H);
      footerY = bookY + bookH - Math.max(28, bookH * 36 / SPREAD_TEX_H);
   }

   private void buildItemLookup() {
      itemToPage.clear();
      List<CompendiumData.Chapter> chapters = CompendiumData.CHAPTERS;
      for (int c = 0; c < chapters.size(); c++) {
         List<CompendiumData.Page> pages = chapters.get(c).pages;
         for (int p = 1; p < pages.size(); p++) {
            CompendiumData.Page page = pages.get(p);
            for (String id : page.itemIds) {
               if (id != null && !id.isEmpty()) {
                  itemToPage.putIfAbsent(id, new int[]{c, p});
               }
            }
            List<CompendiumData.Recipe> recs = page.recipes != null && !page.recipes.isEmpty()
               ? page.recipes : (page.recipe != null ? List.of(page.recipe) : List.of());
            for (CompendiumData.Recipe r : recs) {
               if (r.outputItemId != null && !r.outputItemId.isEmpty()) {
                  itemToPage.putIfAbsent(r.outputItemId, new int[]{c, p});
               }
            }
         }
      }
   }

   private static int chapterColorFor(String name) {
      return switch (name) {
         case "Ores & Materials" -> 0xFFC48824;
         case "Tools & Combat" -> 0xFF3C58A8;
         case "Redstone" -> 0xFFA83232;
         case "Utility" -> 0xFF2D8260;
         default -> 0xFF7840A2;
      };
   }

   private static String chapterIconFor(String name) {
      return switch (name) {
         case "Ores & Materials" -> "useful_ores:scheelite_ore";
         case "Tools & Combat" -> "useful_ores:nyxium_sword";
         case "Redstone" -> "useful_ores:wireless_redstone_relay";
         case "Utility" -> "useful_ores:arcanite_xp_jar";
         default -> "useful_ores:ancient_pedestal";
      };
   }

   private static String chapterFallbackIconFor(String name) {
      return switch (name) {
         case "Ores & Materials" -> "minecraft:diamond_ore";
         case "Tools & Combat" -> "minecraft:diamond_sword";
         case "Redstone" -> "minecraft:redstone";
         case "Utility" -> "minecraft:beacon";
         default -> "minecraft:amethyst_shard";
      };
   }

   private static int materialColorFor(String material) {
      return switch (material.toLowerCase()) {
         case "chromite" -> 0xFF7A8B99;
         case "enderium" -> 0xFF1F7A73;
         case "nyxium" -> 0xFF3F48B8;
         case "phosgene" -> 0xFF429642;
         case "arcanite" -> 0xFF8C3BB8;
         case "fulgurite" -> 0xFFC49222;
         case "osmium" -> 0xFF4C7FA8;
         case "solarite" -> 0xFFD46A1E;
         case "sperrylite" -> 0xFF7D9AB0;
         case "argentite" -> 0xFF8E96A3;
         case "zephyrite" -> 0xFF329EA8;
         case "ilmenite" -> 0xFF5C6678;
         case "scheelite" -> 0xFFB8962E;
         case "voidshard" -> 0xFF5E2B96;
         case "subspace" -> 0xFF2B6CB0;
         case "painite" -> 0xFFB82E4C;
         case "lonsdaleite" -> 0xFF3E9AB8;
         default -> 0xFF8C6226;
      };
   }

   private void playPageSound() {
      Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.7F));
   }

   private void playClickSound() {
      Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.28F, 0.5F));
   }

   private void triggerFlip(int dir) {
      flipTimeMs = System.currentTimeMillis();
      flipDirection = dir;
   }

   private void openBookmarksTab() {
      if (!viewingBookmarks) {
         history.push(new NavState(chapterIndex, pageIndex, spreadIndex, false));
      }
      viewingBookmarks = true;
      viewingSearch = false;
      if (searchBox != null) { searchBox.setVisible(false); searchBox.setFocused(false); }
      chartFullscreen = false;
      fullscreenIllustration = null;
      spreadIndex = 0;
      triggerFlip(1);
      playPageSound();
   }

   private void openChapter(int chapter, boolean pushHistory) {
      if (chapter < 0 || chapter >= CompendiumData.CHAPTERS.size()) return;
      if (pushHistory && (viewingBookmarks || chapter != chapterIndex || pageIndex != 0)) {
         history.push(new NavState(chapterIndex, pageIndex, spreadIndex, viewingBookmarks));
      }
      int dir = chapter >= chapterIndex ? 1 : -1;
      viewingBookmarks = false;
      viewingSearch = false;
      if (searchBox != null) { searchBox.setVisible(false); searchBox.setFocused(false); }
      chapterIndex = chapter;
      pageIndex = 0;
      spreadIndex = 0;
      entryPages = List.of();
      chartFullscreen = false;
      fullscreenIllustration = null;
      chartIndex = 0;
      triggerFlip(dir);
      playPageSound();
   }

   private void openEntry(int chapter, int page, boolean pushHistory) {
      if (chapter < 0 || chapter >= CompendiumData.CHAPTERS.size()) return;
      List<CompendiumData.Page> pages = CompendiumData.CHAPTERS.get(chapter).pages;
      if (page <= 0 || page >= pages.size()) {
         openChapter(chapter, pushHistory);
         return;
      }
      if (pushHistory && (viewingBookmarks || chapter != chapterIndex || page != pageIndex)) {
         history.push(new NavState(chapterIndex, pageIndex, spreadIndex, viewingBookmarks));
      }
      viewingBookmarks = false;
      viewingSearch = false;
      if (searchBox != null) { searchBox.setVisible(false); searchBox.setFocused(false); }
      chapterIndex = chapter;
      pageIndex = page;
      spreadIndex = 0;
      chartFullscreen = false;
      fullscreenIllustration = null;
      chartIndex = 0;
      CompendiumData.Page target = pages.get(page);
      if (target.gridEntries == null && (target.charts == null || target.charts.isEmpty())) {
         entryPages = buildEntryPages(target, pageW);
      } else {
         entryPages = List.of();
      }
      triggerFlip(1);
      playPageSound();
   }

   private void goBack() {
      if (!history.isEmpty()) {
         NavState prev = history.pop();
         viewingBookmarks = prev.bookmarks();
         viewingSearch = false;
         if (searchBox != null) { searchBox.setVisible(false); searchBox.setFocused(false); }
         chapterIndex = Math.max(0, Math.min(prev.chapter(), CompendiumData.CHAPTERS.size() - 1));
         List<CompendiumData.Page> pages = CompendiumData.CHAPTERS.get(chapterIndex).pages;
         pageIndex = Math.max(0, Math.min(prev.page(), pages.size() - 1));
         chartFullscreen = false;
      fullscreenIllustration = null;
         if (!viewingBookmarks && pageIndex > 0) {
            CompendiumData.Page p = pages.get(pageIndex);
            entryPages = (p.gridEntries == null && (p.charts == null || p.charts.isEmpty()))
               ? buildEntryPages(p, pageW) : List.of();
         } else {
            entryPages = List.of();
         }
         spreadIndex = Math.max(0, Math.min(prev.spread(), Math.max(0, totalSpreads() - 1)));
         triggerFlip(-1);
         playPageSound();
      } else if (viewingBookmarks) {
         openChapter(chapterIndex, false);
      } else if (pageIndex > 0) {
         openChapter(chapterIndex, false);
      }
   }

   private int totalSpreads() {
      if (viewingSearch) {
         int leftCap = Math.max(2, (pageBottom - (pageTop + 48)) / 25);
         int rightCap = indexCardsPerRightPage();
         int perSpread = leftCap + rightCap;
         return Math.max(1, (int) Math.ceil(searchResults.size() / (double) Math.max(1, perSpread)));
      }
      if (viewingBookmarks) {
         int perSpread = indexCardsPerLeftPage() + indexCardsPerRightPage();
         return Math.max(1, (int) Math.ceil(SAVED_BOOKMARKS.size() / (double) Math.max(1, perSpread)));
      }
      CompendiumData.Page page = currentPage();
      if (page == null) return 1;
      if (page.gridEntries != null) {
         int perSpread = indexCardsPerLeftPage() + indexCardsPerRightPage();
         return Math.max(1, (int) Math.ceil(page.gridEntries.size() / (double) Math.max(1, perSpread)));
      }
      if (page.charts != null && !page.charts.isEmpty()) {
         return 1;
      }
      return Math.max(1, (int) Math.ceil(entryPages.size() / 2.0));
   }

   private void nextSpread() {
      int max = totalSpreads() - 1;
      if (spreadIndex < max) {
         spreadIndex++;
         triggerFlip(1);
         playPageSound();
      }
   }

   private void prevSpread() {
      if (spreadIndex > 0) {
         spreadIndex--;
         triggerFlip(-1);
         playPageSound();
      }
   }

   private boolean isBookmarked(int chapter, int page) {
      for (Bookmark b : SAVED_BOOKMARKS) {
         if (b.chapter() == chapter && b.page() == page) return true;
      }
      return false;
   }

   private void toggleBookmark() {
      if (viewingBookmarks || pageIndex <= 0) return;
      for (int i = 0; i < SAVED_BOOKMARKS.size(); i++) {
         Bookmark b = SAVED_BOOKMARKS.get(i);
         if (b.chapter() == chapterIndex && b.page() == pageIndex) {
            SAVED_BOOKMARKS.remove(i);
            playClickSound();
            return;
         }
      }
      if (SAVED_BOOKMARKS.size() >= MAX_BOOKMARKS) {
         SAVED_BOOKMARKS.remove(0);
      }
      CompendiumData.Page p = currentPage();
      String iconId = primaryIconForPage(p);
      SAVED_BOOKMARKS.add(new Bookmark(chapterIndex, pageIndex, p != null ? p.title : "", iconId));
      playClickSound();
   }

   private String primaryIconForPage(CompendiumData.Page page) {
      if (page == null) return "minecraft:book";
      if (!page.itemIds.isEmpty()) return page.itemIds.get(0);
      if (page.recipe != null && page.recipe.outputItemId != null) return page.recipe.outputItemId;
      if (page.recipes != null && !page.recipes.isEmpty() && page.recipes.get(0).outputItemId != null) {
         return page.recipes.get(0).outputItemId;
      }
      CompendiumData.Chapter c = currentChapter();
      return c != null ? chapterIconFor(c.name) : "minecraft:book";
   }

   private CompendiumData.Chapter currentChapter() {
      if (CompendiumData.CHAPTERS.isEmpty()) return null;
      chapterIndex = Math.max(0, Math.min(chapterIndex, CompendiumData.CHAPTERS.size() - 1));
      return CompendiumData.CHAPTERS.get(chapterIndex);
   }

   private CompendiumData.Page currentPage() {
      CompendiumData.Chapter c = currentChapter();
      if (c == null || c.pages.isEmpty()) return null;
      pageIndex = Math.max(0, Math.min(pageIndex, c.pages.size() - 1));
      return c.pages.get(pageIndex);
   }

   private static String chapterTranslationKey(String name) {
      return switch (name) {
         case "Ores & Materials" -> "compendium.chapter.ores_materials";
         case "Redstone" -> "compendium.chapter.redstone";
         case "Tools & Combat" -> "compendium.chapter.tools_combat";
         case "Utility" -> "compendium.chapter.utility";
         default -> "compendium.chapter.misc";
      };
   }

   private static int[] findPage(String chapterName, String pageTitle) {
      List<CompendiumData.Chapter> chapters = CompendiumData.CHAPTERS;
      for (int c = 0; c < chapters.size(); c++) {
         CompendiumData.Chapter chapter = chapters.get(c);
         if (!chapter.name.equalsIgnoreCase(chapterName.trim())) continue;
         for (int p = 0; p < chapter.pages.size(); p++) {
            if (chapter.pages.get(p).title.equalsIgnoreCase(pageTitle.trim())) {
               return new int[]{c, p};
            }
         }
      }
      return null;
   }

   private static int findChapterIndex(String chapterName) {
      List<CompendiumData.Chapter> chapters = CompendiumData.CHAPTERS;
      for (int c = 0; c < chapters.size(); c++) {
         if (chapters.get(c).name.equalsIgnoreCase(chapterName.trim())) return c;
      }
      return -1;
   }

   private static int findPageIndexIn(String chapterName, String pageTitle) {
      int[] target = findPage(chapterName, pageTitle);
      return target != null ? target[1] : -1;
   }

   private static List<Word> tokenize(String paragraph) {
      List<Word> words = new ArrayList<>();
      Matcher m = LINK_PATTERN.matcher(paragraph);
      int last = 0;
      while (m.find()) {
         addPlainWords(words, paragraph.substring(last, m.start()));
         String label = m.group(1);
         int[] target = findPage(m.group(2), m.group(3));
         int tc = target != null ? target[0] : -1;
         int tp = target != null ? target[1] : -1;
         for (String w : label.split(" ")) {
            if (!w.isEmpty()) words.add(new Word(w, tc, tp));
         }
         last = m.end();
      }
      addPlainWords(words, paragraph.substring(last));
      return words;
   }

   private static boolean isCjkCodePoint(int cp) {
      return (cp >= 0x3000 && cp <= 0x30FF)
          || (cp >= 0x3400 && cp <= 0x4DBF)
          || (cp >= 0x4E00 && cp <= 0x9FFF)
          || (cp >= 0xAC00 && cp <= 0xD7AF)
          || (cp >= 0xF900 && cp <= 0xFAFF)
          || (cp >= 0xFF00 && cp <= 0xFFEF);
   }

   private static boolean containsCjk(String s) {
      for (int i = 0; i < s.length(); ) {
         int cp = s.codePointAt(i);
         if (isCjkCodePoint(cp)) return true;
         i += Character.charCount(cp);
      }
      return false;
   }

   private static void addPlainWords(List<Word> out, String text) {
      for (String w : text.split(" ")) {
         if (!w.isEmpty()) out.add(new Word(w, -1, -1));
      }
   }

   private List<Line> wrapParagraphs(List<String> paragraphs, int textWidth) {
      List<Line> lines = new ArrayList<>();
      int safeWidth = Math.max(24, textWidth);
      int spaceWidth = this.font.width(" ");
      for (int p = 0; p < paragraphs.size(); p++) {
         List<Word> words = tokenize(paragraphs.get(p));
         List<Word> currentLine = new ArrayList<>();
         int lineWidth = 0;
         for (Word word : words) {
            int wordWidth = this.font.width(word.text());
            if (wordWidth > safeWidth) {
               String remaining = word.text();
               while (!remaining.isEmpty()) {
                  int avail = currentLine.isEmpty() ? safeWidth : (safeWidth - lineWidth - spaceWidth);
                  if (!currentLine.isEmpty() && avail < Math.min(24, safeWidth / 3)) {
                     lines.add(Line.of(currentLine));
                     currentLine = new ArrayList<>();
                     lineWidth = 0;
                     avail = safeWidth;
                  }
                  String chunk = this.font.plainSubstrByWidth(remaining, Math.max(8, avail));
                  if (chunk.isEmpty()) {
                     int cpLen = Character.charCount(remaining.codePointAt(0));
                     chunk = remaining.substring(0, cpLen);
                  }
                  if (!currentLine.isEmpty()) lineWidth += spaceWidth;
                  currentLine.add(new Word(chunk, word.linkChapter(), word.linkPage()));
                  lineWidth += this.font.width(chunk);
                  remaining = remaining.substring(chunk.length());
                  if (!remaining.isEmpty()) {
                     lines.add(Line.of(currentLine));
                     currentLine = new ArrayList<>();
                     lineWidth = 0;
                  }
               }
               continue;
            }
            if (!currentLine.isEmpty() && lineWidth + spaceWidth + wordWidth > safeWidth) {
               lines.add(Line.of(currentLine));
               currentLine = new ArrayList<>();
               lineWidth = 0;
            }
            if (!currentLine.isEmpty()) lineWidth += spaceWidth;
            currentLine.add(word);
            lineWidth += wordWidth;
         }
         if (!currentLine.isEmpty()) lines.add(Line.of(currentLine));
         if (p < paragraphs.size() - 1) lines.add(Line.blankLine());
      }
      return lines;
   }

   private List<String> wrapPlainText(String text, int maxWidth) {
      List<String> lines = new ArrayList<>();
      int safeWidth = Math.max(20, maxWidth);
      StringBuilder current = new StringBuilder();
      for (String word : text.split(" ")) {
         if (word.isEmpty()) continue;
         String candidate = current.isEmpty() ? word : current + " " + word;
         if (this.font.width(candidate) <= safeWidth) {
            current = new StringBuilder(candidate);
         } else {
            if (!current.isEmpty()) {
               lines.add(current.toString());
               current = new StringBuilder();
            }
            if (this.font.width(word) > safeWidth) {
               String remaining = word;
               while (this.font.width(remaining) > safeWidth) {
                  String chunk = this.font.plainSubstrByWidth(remaining, safeWidth);
                  if (chunk.isEmpty()) {
                     int cpLen = Character.charCount(remaining.codePointAt(0));
                     chunk = remaining.substring(0, cpLen);
                  }
                  lines.add(chunk);
                  remaining = remaining.substring(chunk.length());
               }
               current = new StringBuilder(remaining);
            } else {
               current = new StringBuilder(word);
            }
         }
      }
      if (!current.isEmpty()) lines.add(current.toString());
      return lines;
   }

   private String[] wrapLabelTwoLines(String label, int maxWidth) {
      List<String> wrapped = wrapPlainText(label, maxWidth);
      if (wrapped.isEmpty()) return new String[]{""};
      if (wrapped.size() == 1) return new String[]{wrapped.get(0)};
      String first = wrapped.get(0);
      String joiner = containsCjk(label) ? "" : " ";
      String second = String.join(joiner, wrapped.subList(1, wrapped.size()));
      if (this.font.width(second) > maxWidth) {
         second = this.font.plainSubstrByWidth(second, Math.max(8, maxWidth - this.font.width(".."))) + "..";
      }
      return new String[]{first, second};
   }

   private ArmorCardData parseArmorCard(CompendiumData.Page page, List<String> paragraphs, List<String> remainingOut) {
      if (!page.title.endsWith(" Armor Set")) return null;
      String mat = page.title.substring(0, page.title.length() - " Armor Set".length());
      int[] def = null;
      int[] dur = null;
      int ench = 0;
      float tough = 0f;
      int kb = 0;
      for (String p : paragraphs) {
         boolean matchedAny = false;
         Matcher md = ARMOR_DEF_PATTERN.matcher(p);
         if (md.find()) {
            def = new int[]{
               Integer.parseInt(md.group(1)), Integer.parseInt(md.group(2)),
               Integer.parseInt(md.group(3)), Integer.parseInt(md.group(4))
            };
            matchedAny = true;
         }
         Matcher mr = ARMOR_DUR_PATTERN.matcher(p);
         if (mr.find()) {
            dur = new int[]{
               Integer.parseInt(mr.group(1)), Integer.parseInt(mr.group(2)),
               Integer.parseInt(mr.group(3)), Integer.parseInt(mr.group(4))
            };
            matchedAny = true;
         }
         Matcher mm = ARMOR_META_PATTERN.matcher(p);
         if (mm.find()) {
            ench = Integer.parseInt(mm.group(1));
            tough = Float.parseFloat(mm.group(2));
            kb = Integer.parseInt(mm.group(3));
            matchedAny = true;
         }
         if (!matchedAny) {
            remainingOut.add(p);
         }
      }
      if (def == null) {
         remainingOut.clear();
         remainingOut.addAll(paragraphs);
         return null;
      }
      if (dur == null) dur = new int[]{0, 0, 0, 0};
      int totalDef = def[0] + def[1] + def[2] + def[3];
      return new ArmorCardData(mat, materialColorFor(mat), def, dur, totalDef, ench, tough, kb);
   }

   private WeaponCardData parseWeaponCard(CompendiumData.Page page, List<String> paragraphs, List<String> remainingOut) {
      if (!page.title.endsWith(" Weapons & Tools")) return null;
      String mat = page.title.substring(0, page.title.length() - " Weapons & Tools".length());
      int dur = 0;
      float speed = 0f;
      float dmgBonus = 0f;
      int ench = 0;
      float[] dmgs = new float[5];
      float[] spds = new float[5];
      boolean foundMat = false;
      boolean foundTools = false;
      for (String p : paragraphs) {
         boolean matchedAny = false;
         Matcher m = TOOL_MAT_PATTERN.matcher(p);
         if (m.find()) {
            dur = Integer.parseInt(m.group(1));
            speed = Float.parseFloat(m.group(2));
            dmgBonus = Float.parseFloat(m.group(3));
            ench = Integer.parseInt(m.group(4));
            foundMat = true;
            matchedAny = true;
         }
         Matcher ms = TOOL_STAT_PATTERN.matcher(p);
         while (ms.find()) {
            int idx = switch (ms.group(1).toLowerCase()) {
               case "sword" -> 0;
               case "pickaxe" -> 1;
               case "axe" -> 2;
               case "shovel" -> 3;
               case "hoe" -> 4;
               default -> -1;
            };
            if (idx >= 0) {
               dmgs[idx] = Float.parseFloat(ms.group(2));
               spds[idx] = Float.parseFloat(ms.group(3));
               foundTools = true;
               matchedAny = true;
            }
         }
         if (!matchedAny) {
            remainingOut.add(p);
         }
      }
      if (!foundMat || !foundTools) {
         remainingOut.clear();
         remainingOut.addAll(paragraphs);
         return null;
      }
      return new WeaponCardData(mat, materialColorFor(mat), dur, speed, dmgBonus, ench, dmgs, spds);
   }

   private OreCardData parseOreCard(CompendiumData.Page page, List<String> paragraphs, List<String> remainingOut) {
      if (page.imageId == null || !page.imageId.endsWith("_book.png")) return null;
      String dim = "Overworld";
      int yMin = -64, yMax = 64, veinSize = 0, veinsPerChunk = 0;
      int dur = 0;
      float spd = 0f, dmg = 0f;
      String tier = "";
      boolean foundGeo = false;
      boolean foundTool = false;
      for (String p : paragraphs) {
         if (p.startsWith("Found:")) {
            String low = p.toLowerCase();
            if (low.contains("nether")) dim = "The Nether";
            else if (low.contains("end")) dim = "The End";
            else dim = "Overworld";
            Matcher ym = Y_RANGE_PATTERN.matcher(p);
            if (ym.find()) {
               yMin = Integer.parseInt(ym.group(1));
               yMax = Integer.parseInt(ym.group(2));
               foundGeo = true;
            }
            Matcher vm = VEIN_PATTERN.matcher(p);
            if (vm.find()) {
               veinSize = Integer.parseInt(vm.group(1));
               veinsPerChunk = Integer.parseInt(vm.group(2));
            }
            if (foundGeo) continue;
         }
         if (p.startsWith("Tool stats:")) {
            Matcher tm = TOOL_MAT_PATTERN.matcher(p);
            if (tm.find()) {
               dur = Integer.parseInt(tm.group(1));
               spd = Float.parseFloat(tm.group(2));
               dmg = Float.parseFloat(tm.group(3));
               foundTool = true;
            }
            Matcher tr = TIER_PATTERN.matcher(p);
            if (tr.find()) {
               tier = tr.group(1);
            }
            if (foundTool) continue;
         }
         remainingOut.add(p);
      }
      if (!foundGeo && !foundTool) {
         remainingOut.clear();
         remainingOut.addAll(paragraphs);
         return null;
      }
      return new OreCardData(page.title, materialColorFor(page.title), dim, yMin, yMax, veinSize, veinsPerChunk, dur, spd, dmg, tier);
   }

   private int bannerHeight(int width) {
      return Math.max(18, Math.min(40, width * BANNER_NATIVE_H / BANNER_NATIVE_W));
   }

   private int artworkHeight(CompendiumData.Page page, int width) {
      if (page.imageId != null && page.imageWidth > 0 && page.imageHeight > 0) {
         int destW = Math.min(page.imageWidth, width - 4);
         return Math.max(14, Math.min(44, page.imageHeight * destW / page.imageWidth));
      }
      return bannerHeight(width - 4);
   }

   private List<BookPage> buildEntryPages(CompendiumData.Page page, int textWidth) {
      List<String> rawParagraphs = page.textFile != null
         ? CompendiumTextLoader.getParagraphs(page.textFile)
         : page.paragraphs;

      List<String> filteredParagraphs = new ArrayList<>();
      ArmorCardData armorCard = parseArmorCard(page, rawParagraphs, filteredParagraphs);
      WeaponCardData weaponCard = armorCard == null ? parseWeaponCard(page, rawParagraphs, filteredParagraphs) : null;
      OreCardData oreCard = (armorCard == null && weaponCard == null) ? parseOreCard(page, rawParagraphs, filteredParagraphs) : null;
      boolean isPickaxeTable = page.title.equals("Pickaxe Tier List");
      String logicGateType = logicGateTypeFor(page.title);
      if (isPickaxeTable) {
         filteredParagraphs.clear();
         filteredParagraphs.add("A pickaxe mines blocks at its tier or lower. Hover any pickaxe icon above for its full name.");
      } else if (armorCard == null && weaponCard == null && oreCard == null) {
         filteredParagraphs.clear();
         if (rawParagraphs != null) {
            filteredParagraphs.addAll(rawParagraphs);
         }
      }

      List<Line> allLines = wrapParagraphs(filteredParagraphs, textWidth);
      List<CompendiumData.Recipe> recipes = page.recipes != null && !page.recipes.isEmpty()
         ? page.recipes
         : (page.recipe != null ? List.of(page.recipe) : List.of());

      int lineUnit = this.font.lineHeight + 2;
      int usableH = Math.max(70, pageBottom - pageTop - 4);

      int firstHeaderH = 26;
      if (armorCard != null) {
         firstHeaderH += 134;
      } else if (weaponCard != null) {
         firstHeaderH += 138;
      } else if (isPickaxeTable) {
         firstHeaderH += 144;
      } else if (logicGateType != null) {
         firstHeaderH += 94;
      } else {
         if (page.imageId != null) {
            firstHeaderH += artworkHeight(page, textWidth) + 6;
         }
         if (oreCard != null) {
            firstHeaderH += 62;
         }
      }
      int contHeaderH = 14;

      List<BookPage> pages = new ArrayList<>();
      int idx = 0;
      boolean first = true;
      int lastUsedH = 0;

      while (idx < allLines.size() || first) {
         int headerH = first ? firstHeaderH : contHeaderH;
         int cap = Math.max(0, usableH - headerH);
         int maxLines = cap / lineUnit;
         int end = Math.min(allLines.size(), idx + maxLines);
         if (end < allLines.size() && allLines.size() - end <= 1 && maxLines > 0 && cap - maxLines * lineUnit >= -2) {
            end = allLines.size();
         }
         List<Line> slice = idx < end ? new ArrayList<>(allLines.subList(idx, end)) : new ArrayList<>();
         while (!slice.isEmpty() && slice.get(0).blank()) slice.remove(0);
         while (!slice.isEmpty() && slice.get(slice.size() - 1).blank()) slice.remove(slice.size() - 1);

         pages.add(new BookPage(
            first,
            first ? armorCard : null,
            first ? weaponCard : null,
            first ? oreCard : null,
            first && isPickaxeTable,
            first ? logicGateType : null,
            null,
            slice,
            new ArrayList<>()
         ));
         lastUsedH = headerH + slice.size() * lineUnit;
         idx = end;
         first = false;
         if (idx >= allLines.size()) break;
      }

      if (!recipes.isEmpty()) {
         int rIdx = 0;
         BookPage lastPage = pages.get(pages.size() - 1);
         int remaining = usableH - lastUsedH - 4;
         if (lastPage.armorCard() == null && lastPage.weaponCard() == null && !lastPage.pickaxeTable()) {
            while (rIdx < recipes.size()) {
               CompendiumData.Recipe r = recipes.get(rIdx);
               int rh = recipeCardHeight(r);
               if (rh <= remaining) {
                  lastPage.recipes().add(r);
                  remaining -= (rh + 5);
                  rIdx++;
                  if (r.type == CompendiumData.Recipe.Type.BREWING) break;
               } else {
                  break;
               }
            }
         }
         while (rIdx < recipes.size()) {
            List<CompendiumData.Recipe> batch = new ArrayList<>();
            int usedH = contHeaderH + 4;
            while (rIdx < recipes.size()) {
               CompendiumData.Recipe r = recipes.get(rIdx);
               int rh = recipeCardHeight(r);
               if (!batch.isEmpty() && usedH + rh + 5 > usableH) break;
               batch.add(r);
               usedH += rh + 5;
               rIdx++;
               if (r.type == CompendiumData.Recipe.Type.BREWING) break;
            }
            pages.add(new BookPage(false, null, null, null, false, null, null, List.of(), batch));
         }
      }

      List<String> illustrations = illustrationsForPage(page.title);
      if (!illustrations.isEmpty()) {
         for (int ii = 0; ii < illustrations.size(); ii++) {
            pages.add(new BookPage(false, null, null, null, false, null, illustrations.get(ii), List.of(), List.of()));
         }
      }

      return pages;
   }

   private int recipeCardHeight(CompendiumData.Recipe recipe) {
      int extra = recipeTitleExtraHeight(recipe, pageW);
      if (recipe.type == CompendiumData.Recipe.Type.BREWING) return 90 + extra;
      if (recipe.type == CompendiumData.Recipe.Type.SMELTING) return 70 + extra;
      return 72 + extra;
   }

   private int recipeTitleExtraHeight(CompendiumData.Recipe recipe, int width) {
      String outName = labelForItem(recipe.outputItemId);
      String badge = switch (recipe.type) {
         case CRAFTING -> "CRAFT";
         case SMELTING -> "SMELT";
         case BREWING -> "BREW";
      };
      int bw = this.font.width(badge) + 6;
      int maxNameW = Math.max(30, width - bw - 10);
      List<String> wrapped = wrapPlainText(outName, maxNameW);
      return wrapped.size() > 1 ? this.font.lineHeight : 0;
   }

   private int indexCardsPerLeftPage() {
      int avail = Math.max(40, pageBottom - (pageTop + 26));
      return Math.max(2, avail / 25);
   }

   private int indexCardsPerRightPage() {
      int avail = Math.max(40, pageBottom - (pageTop + 2));
      return Math.max(2, avail / 25);
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      renderBookScreen(graphics, mouseX, mouseY);
   }

   private void renderBookScreen(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      clickBoxes.clear();
      hoveredItemStack = ItemStack.EMPTY;
      hoveredUiTooltip = null;
      currentMouseX = mouseX;
      currentMouseY = mouseY;

      CompendiumData.Page page = currentPage();
      if (chartFullscreen && page != null && page.charts != null && !page.charts.isEmpty()) {
         renderChartFullscreen(graphics, page, mouseX, mouseY);
         return;
      }
      if (fullscreenIllustration != null) {
         renderIllustrationFullscreen(graphics, fullscreenIllustration, mouseX, mouseY);
         return;
      }

      graphics.fillGradient(0, 0, this.width, this.height, 0xB80E0A06, 0xD8140E08);

      renderChapterAndBookmarkTabs(graphics, mouseX, mouseY);

      graphics.fill(bookX + 5, bookY + 6, bookX + bookW + 5, bookY + bookH + 6, 0x66000000);
      blitTex(graphics, BOOK_SPREAD_TEXTURE, bookX, bookY, 0, 0, bookW, bookH, bookW, bookH);

      renderCloseClasp(graphics, mouseX, mouseY);
      if (!viewingBookmarks && pageIndex > 0) {
         renderBookmarkToggle(graphics, mouseX, mouseY);
      }

      if (viewingSearch) {
         renderSearchSpread(graphics, mouseX, mouseY);
      } else if (viewingBookmarks) {
         renderBookmarksSpread(graphics, mouseX, mouseY);
      } else if (page != null) {
         if (page.gridEntries != null) {
            renderIndexSpread(graphics, page, mouseX, mouseY);
         } else if (page.charts != null && !page.charts.isEmpty()) {
            renderChartSpread(graphics, page, mouseX, mouseY);
         } else {
            renderEntrySpread(graphics, page, mouseX, mouseY);
         }
      }

      renderSpreadNavigation(graphics, mouseX, mouseY);
      renderPageFlipSweep(graphics);

      long openElapsed = System.currentTimeMillis() - openTimeMs;
      if (openElapsed < 150L) {
         int openAlpha = (int) ((1.0f - openElapsed / 150.0f) * 90.0f);
         graphics.fill(bookX, bookY, bookX + bookW, bookY + bookH, (Math.max(0, Math.min(255, openAlpha)) << 24) | 0x1A1008);
      }

      if (!hoveredItemStack.isEmpty()) {
         renderItemTooltip(graphics, hoveredItemStack, mouseX, mouseY);
      } else if (hoveredUiTooltip != null) {
         renderBookTooltip(graphics, hoveredUiTooltip, mouseX, mouseY);
      }
   }

   private void renderChapterAndBookmarkTabs(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      List<CompendiumData.Chapter> chapters = CompendiumData.CHAPTERS;
      int tabH = 24;
      int gap = 4;
      int bmGap = 8;
      int totalH = (chapters.size() + 1) * tabH + (chapters.size() - 1) * gap + bmGap;
      int startY = bookY + Math.max(14, (bookH - totalH) / 2);

      for (int i = 0; i < chapters.size(); i++) {
         int idx = i;
         CompendiumData.Chapter chap = chapters.get(i);
         boolean active = !viewingBookmarks && (i == chapterIndex);
         int ty = startY + i * (tabH + gap);
         int baseW = 24;
         int tx = bookX - baseW + 4;
         boolean hovered = mouseX >= tx - 4 && mouseX < bookX + 4 && mouseY >= ty && mouseY < ty + tabH;
         int slide = active ? 4 : (hovered ? 3 : 0);
         int drawX = tx - slide;
         int drawW = baseW + slide;
         int col = chapterColorFor(chap.name);
         drawSideTab(graphics, drawX, ty, drawW, tabH, col, active);

         Item iconItem = resolveIconWithFallback(chapterIconFor(chap.name), chapterFallbackIconFor(chap.name));
         if (iconItem != null) {
            drawItem(graphics, new ItemStack(iconItem), drawX + (active ? 6 : 4), ty + 4);
         }

         String chapName = Component.translatable(chapterTranslationKey(chap.name)).getString();
         int entryCount = Math.max(0, chap.pages.size() - 1);
         if (hovered) {
            hoveredUiTooltip = chapName + " (" + entryCount + ")";
         }
         clickBoxes.add(new HitBox(drawX, ty, drawW, tabH, () -> openChapter(idx, true)));
      }

      int bmY = startY + chapters.size() * (tabH + gap) + bmGap - gap;
      int baseW = 24;
      int tx = bookX - baseW + 4;
      boolean bmHovered = mouseX >= tx - 4 && mouseX < bookX + 4 && mouseY >= bmY && mouseY < bmY + tabH;
      int slide = viewingBookmarks ? 4 : (bmHovered ? 3 : 0);
      int drawX = tx - slide;
      int drawW = baseW + slide;
      drawSideTab(graphics, drawX, bmY, drawW, tabH, 0xFF9E2622, viewingBookmarks);

      int iconX = drawX + (viewingBookmarks ? 8 : 6);
      blitWidget(graphics, iconX, bmY + 2, 188, 0, 14, 20);
      if (!SAVED_BOOKMARKS.isEmpty()) {
         String cnt = String.valueOf(SAVED_BOOKMARKS.size());
         drawText(graphics, Component.literal(cnt), drawX + 4, bmY + 14, 0xFFFFE599);
      }
      if (bmHovered) {
         hoveredUiTooltip = Component.translatable("compendium.ui.bookmarks_count", SAVED_BOOKMARKS.size()).getString();
      }
      clickBoxes.add(new HitBox(drawX, bmY, drawW, tabH, this::openBookmarksTab));

      int rtx = bookX + bookW - 4;
      int srchY = bookY + 26;
      boolean srchHov = mouseX >= rtx && mouseX < rtx + baseW + 4 && mouseY >= srchY && mouseY < srchY + tabH;
      int srchSlide = viewingSearch ? 4 : (srchHov ? 3 : 0);
      int srchW = baseW + srchSlide;
      drawRightSideTab(graphics, rtx, srchY, srchW, tabH, 0xFF2B6CB0, viewingSearch);
      drawItem(graphics, new ItemStack(net.minecraft.world.item.Items.SPYGLASS), rtx + (viewingSearch ? 6 : 4), srchY + 4);
      if (srchHov) {
         hoveredUiTooltip = Component.translatable("compendium.ui.search").getString();
      }
      clickBoxes.add(new HitBox(rtx, srchY, srchW, tabH, this::openSearchTab));
   }

   private void openSearchTab() {
      playClickSound();
      viewingSearch = true;
      viewingBookmarks = false;
      spreadIndex = 0;
      rebuildSearchResults();
      if (searchBox != null) {
         searchBox.setVisible(true);
         searchBox.setFocused(true);
         this.setFocused(searchBox);
      }
   }

   private void rebuildSearchResults() {
      searchResults.clear();
      String q = searchQuery == null ? "" : searchQuery.trim().toLowerCase(java.util.Locale.ROOT);
      for (int c = 0; c < CompendiumData.CHAPTERS.size(); c++) {
         CompendiumData.Chapter ch = CompendiumData.CHAPTERS.get(c);
         String chapName = ch.name;
         for (int p = 1; p < ch.pages.size(); p++) {
            CompendiumData.Page pg = ch.pages.get(p);
            boolean match = q.isEmpty()
                || pg.title.toLowerCase(java.util.Locale.ROOT).contains(q)
                || chapName.toLowerCase(java.util.Locale.ROOT).contains(q);
            if (!match) {
               for (String id : pg.itemIds) {
                  if (id.toLowerCase(java.util.Locale.ROOT).contains(q)) {
                     match = true;
                     break;
                  }
                  net.minecraft.world.item.Item item = resolveItem(id);
                  if (item != null && new ItemStack(item).getHoverName().getString().toLowerCase(java.util.Locale.ROOT).contains(q)) {
                     match = true;
                     break;
                  }
               }
            }
            if (match) {
               String iconId = pg.itemIds.isEmpty() ? ch.iconItemId : pg.itemIds.get(0);
               searchResults.add(new SearchHit(c, p, pg.title, chapName, iconId));
            }
         }
      }
   }

   private void renderSearchSpread(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      drawFittedText(graphics, Component.translatable("compendium.ui.search"), leftX + 2, pageTop + 1, pageW - 4, INK_TITLE);
      drawFittedText(graphics, Component.translatable("compendium.ui.search_results", searchResults.size()), leftX + 2, pageTop + 11, pageW - 4, INK_MUTED);
      drawDivider(graphics, leftX, pageTop + 21, pageW);

      if (searchResults.isEmpty()) {
         List<String> lines = wrapPlainText(Component.translatable("compendium.ui.search_empty").getString(), pageW - 8);
         int y = pageTop + 50;
         for (String l : lines) {
            drawText(graphics, Component.literal(l), leftX + 4, y, INK_MUTED);
            y += this.font.lineHeight + 3;
         }
         return;
      }

      int leftCap = Math.max(2, (pageBottom - (pageTop + 48)) / 25);
      int rightCap = indexCardsPerRightPage();
      int perSpread = leftCap + rightCap;
      int start = spreadIndex * perSpread;
      int leftEnd = Math.min(searchResults.size(), start + leftCap);
      renderSearchCards(graphics, start, leftEnd, leftX, pageTop + 48, pageW, mouseX, mouseY);
      int rightEnd = Math.min(searchResults.size(), leftEnd + rightCap);
      if (leftEnd < rightEnd) {
         renderSearchCards(graphics, leftEnd, rightEnd, rightX, pageTop + 2, pageW, mouseX, mouseY);
      }
   }

   private void renderSearchCards(GuiGraphicsExtractor graphics, int start, int end, int areaX, int areaY, int areaW, int mouseX, int mouseY) {
      int gapY = 3;
      int cardH = 22;
      int y = areaY;
      for (int i = start; i < end; i++) {
         SearchHit hit = searchResults.get(i);
         boolean hov = mouseX >= areaX && mouseX < areaX + areaW && mouseY >= y && mouseY < y + cardH;
         drawParchmentCard(graphics, areaX, y, areaW, cardH, hov);
         net.minecraft.world.item.Item iconItem = resolveItem(hit.iconId());
         if (iconItem != null) {
            drawItem(graphics, new ItemStack(iconItem), areaX + 3, y + 3);
         }
         drawFittedText(graphics, Component.literal(hit.title()), areaX + 22, y + 3, areaW - 26, hov ? INK_LINK_HOVER : INK_TITLE);
         drawFittedText(graphics, Component.literal(hit.chapterName()), areaX + 22, y + 12, areaW - 26, INK_MUTED);
         final int chIdx = hit.chapter();
         final int pgIdx = hit.page();
         clickBoxes.add(new HitBox(areaX, y, areaW, cardH, () -> openEntry(chIdx, pgIdx, true)));
         y += cardH + gapY;
      }
   }

   private void drawSideTab(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int col, boolean active) {
      int dark = darken(col, 0.55f);
      int light = lighten(col, 0.28f);
      graphics.fill(x + 2, y + 2, x + w, y + h + 2, 0x55000000);
      graphics.fill(x, y, x + w, y + h, 0xFF24130A);
      graphics.fill(x + 1, y + 1, x + w, y + h - 1, col);
      graphics.fill(x + 1, y + 1, x + w, y + 2, light);
      graphics.fill(x + 1, y + h - 2, x + w, y + h - 1, dark);
      graphics.fill(x + 1, y + 1, x + 2, y + h - 1, light);
      if (active) {
         graphics.fill(x + 3, y + 3, x + 5, y + h - 3, 0xFFF2CA68);
      }
   }


   private void drawRightSideTab(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int col, boolean active) {
      int dark = darken(col, 0.55f);
      int light = lighten(col, 0.28f);
      graphics.fill(x, y + 2, x + w + 2, y + h + 2, 0x55000000);
      graphics.fill(x, y, x + w, y + h, 0xFF24130A);
      graphics.fill(x, y + 1, x + w - 1, y + h - 1, col);
      graphics.fill(x, y + 1, x + w - 1, y + 2, light);
      graphics.fill(x, y + h - 2, x + w - 1, y + h - 1, dark);
      graphics.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, dark);
      if (active) {
         graphics.fill(x + w - 5, y + 3, x + w - 3, y + h - 3, 0xFFF2CA68);
      }
   }

   private void renderCloseClasp(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int cx = bookX + bookW - 18;
      int cy = bookY + 4;
      boolean hov = mouseX >= cx && mouseX < cx + 14 && mouseY >= cy && mouseY < cy + 14;
      blitWidget(graphics, cx, cy, hov ? 146 : 132, 0, 14, 14);
      if (hov) hoveredUiTooltip = Component.translatable("compendium.button.done").getString();
      clickBoxes.add(new HitBox(cx, cy, 14, 14, () -> {
         playClickSound();
         this.onClose();
      }));
   }

   private void renderBookmarkToggle(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int rx = bookX + bookW - 38;
      int ry = bookY + 4;
      boolean pinned = isBookmarked(chapterIndex, pageIndex);
      boolean hov = mouseX >= rx && mouseX < rx + 14 && mouseY >= ry && mouseY < ry + 22;
      int u = pinned ? 188 : (hov ? 174 : 160);
      blitWidget(graphics, rx, ry + (hov ? 1 : 0), u, 0, 14, 22);
      if (hov) {
         hoveredUiTooltip = Component.translatable(pinned ? "compendium.ui.remove_bookmark" : "compendium.ui.bookmark_page").getString();
      }
      clickBoxes.add(new HitBox(rx, ry, 14, 22, this::toggleBookmark));
   }

   private void renderBookmarksSpread(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      blitWidget(graphics, leftX + 2, pageTop - 2, 188, 0, 14, 20);
      drawFittedText(graphics, Component.translatable("compendium.ui.bookmarks"), leftX + 20, pageTop + 1, pageW - 24, INK_TITLE);
      drawFittedText(graphics, Component.translatable("compendium.ui.pinned_count", SAVED_BOOKMARKS.size()), leftX + 20, pageTop + 11, pageW - 24, INK_MUTED);
      drawDivider(graphics, leftX, pageTop + 21, pageW);

      if (SAVED_BOOKMARKS.isEmpty()) {
         List<String> lines = wrapPlainText(Component.translatable("compendium.ui.bookmarks_empty").getString(), pageW - 8);
         int y = pageTop + 42;
         for (String l : lines) {
            drawText(graphics, Component.literal(l), leftX + 4, y, INK_MUTED);
            y += this.font.lineHeight + 3;
         }
         int bh = bannerHeight(pageW - 10);
         drawFramedBanner(graphics, rightX + 5, pageTop + 48, pageW - 10, bh);
         return;
      }

      int leftCap = indexCardsPerLeftPage();
      int rightCap = indexCardsPerRightPage();
      int perSpread = leftCap + rightCap;
      int start = spreadIndex * perSpread;
      int leftEnd = Math.min(SAVED_BOOKMARKS.size(), start + leftCap);
      renderBookmarkCards(graphics, start, leftEnd, leftX, pageTop + 26, pageW, mouseX, mouseY);
      int rightEnd = Math.min(SAVED_BOOKMARKS.size(), leftEnd + rightCap);
      if (leftEnd < rightEnd) {
         renderBookmarkCards(graphics, leftEnd, rightEnd, rightX, pageTop + 2, pageW, mouseX, mouseY);
      }
   }

   private void renderBookmarkCards(GuiGraphicsExtractor graphics, int start, int end,
                                    int areaX, int areaY, int areaW, int mouseX, int mouseY) {
      int gapY = 3;
      int cardW = areaW;
      int cardH = 22;
      int row = 0;
      for (int i = start; i < end; i++) {
         int removeIdx = i;
         Bookmark bm = SAVED_BOOKMARKS.get(i);
         int cx = areaX;
         int cy = areaY + row * (cardH + gapY);
         if (cy + cardH > pageBottom) break;

         int rx = cx + cardW - 12;
         int ry = cy + (cardH - this.font.lineHeight) / 2;
         boolean remHov = mouseX >= rx - 1 && mouseX < rx + 10 && mouseY >= cy + 2 && mouseY < cy + cardH - 2;
         boolean hov = !remHov && mouseX >= cx && mouseX < cx + cardW && mouseY >= cy && mouseY < cy + cardH;

         drawParchmentCard(graphics, cx, cy, cardW, cardH, hov);
         int slotX = cx + 2;
         int slotY = cy + (cardH - 18) / 2;
         blitWidget(graphics, slotX, slotY, hov ? 66 : 48, 40, 18, 18);
         Item item = resolveItem(bm.iconId());
         if (item != null) drawItem(graphics, new ItemStack(item), slotX + 1, slotY + 1);

         String title = localizedPageTitleText(bm.title());
         renderFullRowTitle(graphics, title, slotX + 21, cy, Math.max(24, cardW - 36), cardH, hov);

         drawText(graphics, Component.literal("x"), rx + 2, ry, remHov ? INK_LINK_HOVER : INK_MUTED);
         if (remHov) hoveredUiTooltip = Component.translatable("compendium.ui.remove_bookmark").getString();
         clickBoxes.add(new HitBox(cx, cy, cardW, cardH, () -> openEntry(bm.chapter(), bm.page(), true)));
         clickBoxes.add(new HitBox(rx - 1, cy + 2, 11, cardH - 4, () -> {
            if (removeIdx >= 0 && removeIdx < SAVED_BOOKMARKS.size()) {
               SAVED_BOOKMARKS.remove(removeIdx);
               playClickSound();
            }
         }));
         row++;
      }
   }

   private void renderIndexSpread(GuiGraphicsExtractor graphics, CompendiumData.Page page, int mouseX, int mouseY) {
      List<CompendiumData.GridEntry> entries = page.gridEntries;
      int leftCap = indexCardsPerLeftPage();
      int rightCap = indexCardsPerRightPage();
      int perSpread = leftCap + rightCap;
      int totalSp = Math.max(1, (int) Math.ceil(entries.size() / (double) Math.max(1, perSpread)));
      spreadIndex = Math.max(0, Math.min(spreadIndex, totalSp - 1));

      CompendiumData.Chapter chap = currentChapter();
      String chapRaw = chap != null ? chap.name : "Misc";
      String chapTitle = chap != null
         ? Component.translatable(chapterTranslationKey(chap.name)).getString()
         : localizedPageTitleText(page.title);

      Item chapIcon = resolveIconWithFallback(chapterIconFor(chapRaw), chapterFallbackIconFor(chapRaw));
      if (chapIcon != null) {
         blitWidget(graphics, leftX, pageTop - 1, 48, 40, 18, 18);
         drawItem(graphics, new ItemStack(chapIcon), leftX + 1, pageTop);
      }
      drawText(graphics, Component.literal(chapTitle), leftX + 22, pageTop + 1, INK_TITLE);
      drawText(graphics, Component.literal(entries.size() + " entries"), leftX + 22, pageTop + 11, INK_MUTED);
      drawDivider(graphics, leftX, pageTop + 21, pageW);

      int startIdx = spreadIndex * perSpread;
      int leftEnd = Math.min(entries.size(), startIdx + leftCap);
      renderIndexGridColumn(graphics, entries, startIdx, leftEnd, leftX, pageTop + 26, pageW, mouseX, mouseY);

      int rightStart = leftEnd;
      int rightEnd = Math.min(entries.size(), rightStart + rightCap);
      if (rightStart < rightEnd) {
         renderIndexGridColumn(graphics, entries, rightStart, rightEnd, rightX, pageTop + 2, pageW, mouseX, mouseY);
      } else if (spreadIndex == 0) {
         int bh = bannerHeight(pageW - 8);
         int by = pageTop + Math.max(16, (pageBottom - pageTop - bh - 44) / 2);
         drawFramedBanner(graphics, rightX + 4, by, pageW - 8, bh);
         String hint = "Select any entry to explore";
         drawText(graphics, Component.literal(hint), rightX + (pageW - this.font.width(hint)) / 2, by + bh + 12, INK_MUTED);
      }
   }

   private void renderIndexGridColumn(GuiGraphicsExtractor graphics, List<CompendiumData.GridEntry> entries,
                                      int start, int end, int areaX, int areaY, int areaW,
                                      int mouseX, int mouseY) {
      int gapY = 3;
      int cardW = areaW;
      int cardH = 22;
      int row = 0;
      for (int i = start; i < end; i++) {
         CompendiumData.GridEntry entry = entries.get(i);
         int cx = areaX;
         int cy = areaY + row * (cardH + gapY);
         if (cy + cardH > pageBottom) break;

         boolean hov = mouseX >= cx && mouseX < cx + cardW && mouseY >= cy && mouseY < cy + cardH;
         drawParchmentCard(graphics, cx, cy, cardW, cardH, hov);

         List<String> ids = entry.itemIds != null && !entry.itemIds.isEmpty()
            ? entry.itemIds : List.of(entry.itemId);
         int cycleIdx = ids.size() > 1 ? (int) ((System.currentTimeMillis() / 1200L) % ids.size()) : 0;
         Item item = resolveItem(ids.get(cycleIdx));

         int slotX = cx + 2;
         int slotY = cy + (cardH - 18) / 2;
         blitWidget(graphics, slotX, slotY, hov ? 66 : 48, 40, 18, 18);
         if (item != null) {
            drawItem(graphics, new ItemStack(item), slotX + 1, slotY + 1);
         }

         String fullLabel = entry.label != null ? localizedPageTitleText(entry.label) : labelForItem(ids.get(0));
         renderFullRowTitle(graphics, fullLabel, slotX + 21, cy, Math.max(24, cardW - 26), cardH, hov);

         int tc = findChapterIndex(entry.targetChapter);
         int tp = findPageIndexIn(entry.targetChapter, entry.targetPage);
         if (tc >= 0 && tp >= 0) {
            clickBoxes.add(new HitBox(cx, cy, cardW, cardH, () -> openEntry(tc, tp, true)));
         }
         row++;
      }
   }

   private void renderFullRowTitle(GuiGraphicsExtractor graphics, String fullLabel, int x, int cardY, int maxW, int cardH, boolean hov) {
      int mainCol = hov ? INK_LINK_HOVER : INK_TITLE;
      if (this.font.width(fullLabel) <= maxW) {
         int ty = cardY + (cardH - this.font.lineHeight) / 2;
         drawText(graphics, Component.literal(fullLabel), x, ty, mainCol);
         return;
      }
      List<String> wrapped = wrapPlainText(fullLabel, maxW);
      if (wrapped.size() <= 2) {
         int blockH = wrapped.size() * (this.font.lineHeight + 1) - 1;
         int ty = cardY + (cardH - blockH) / 2;
         for (String l : wrapped) {
            drawText(graphics, Component.literal(l), x, ty, mainCol);
            ty += this.font.lineHeight + 1;
         }
         return;
      }
      int lineStep = Math.max(7, (cardH - 2) / Math.min(3, wrapped.size()));
      int ty = cardY + 1;
      for (int li = 0; li < Math.min(3, wrapped.size()); li++) {
         drawFittedText(graphics, Component.literal(wrapped.get(li)), x, ty, maxW, mainCol);
         ty += lineStep;
      }
   }

   private String clipText(String s, int maxW) {
      if (this.font.width(s) <= maxW) return s;
      return this.font.plainSubstrByWidth(s, Math.max(8, maxW - this.font.width(".."))) + "..";
   }

   private void renderEntrySpread(GuiGraphicsExtractor graphics, CompendiumData.Page page, int mouseX, int mouseY) {
      if (entryPages.isEmpty()) {
         entryPages = buildEntryPages(page, pageW);
      }
      int totalSp = Math.max(1, (int) Math.ceil(entryPages.size() / 2.0));
      spreadIndex = Math.max(0, Math.min(spreadIndex, totalSp - 1));

      int leftIdx = spreadIndex * 2;
      int rightIdx = leftIdx + 1;

      if (leftIdx < entryPages.size()) {
         renderSingleEntryPage(graphics, page, entryPages.get(leftIdx), leftX, true, mouseX, mouseY);
      }
      if (rightIdx < entryPages.size()) {
         renderSingleEntryPage(graphics, page, entryPages.get(rightIdx), rightX, false, mouseX, mouseY);
      }
   }

   private void renderSingleEntryPage(GuiGraphicsExtractor graphics, CompendiumData.Page page, BookPage bp,
                                      int x, boolean isLeftPage, int mouseX, int mouseY) {
      int y = pageTop;
      if (bp.isFirstPage()) {
         int backW = 0;
         if (isLeftPage) {
            boolean backHov = mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 14;
            blitWidget(graphics, x, y + 1, backHov ? 114 : 96, 0, 18, 14);
            if (backHov) {
               hoveredUiTooltip = Component.translatable(history.isEmpty() ? "compendium.ui.back_index" : "compendium.ui.return_prev").getString();
            }
            clickBoxes.add(new HitBox(x, y, 18, 16, this::goBack));
            backW = 20;
         }

         Item primary = resolveItem(primaryIconForPage(page));
         int titleX = x + backW;
         if (primary != null) {
            drawItem(graphics, new ItemStack(primary), titleX, y);
            titleX += 18;
         }
         String title = localizedPageTitleText(page.title);
         int maxTitleW = Math.max(30, x + pageW - titleX);
         List<String> tLines = wrapPlainText(title, maxTitleW);
         int ty = tLines.size() <= 1 ? y + 4 : y;
         for (String tl : tLines) {
            drawText(graphics, Component.literal(tl), titleX, ty, INK_TITLE);
            ty += this.font.lineHeight + 1;
         }
         y += Math.max(18, tLines.size() * (this.font.lineHeight + 1) + 2);
         drawDivider(graphics, x, y, pageW);
         y += 6;

         if (bp.armorCard() != null) {
            y += renderArmorShowcaseCard(graphics, page, bp.armorCard(), x, y, pageW, mouseX, mouseY) + 6;
         } else if (bp.weaponCard() != null) {
            y += renderWeaponShowcaseCard(graphics, page, bp.weaponCard(), x, y, pageW, mouseX, mouseY) + 6;
         } else if (bp.pickaxeTable()) {
            y += renderPickaxeTierTable(graphics, x, y, pageW, mouseX, mouseY) + 6;
         } else if (bp.logicGateType() != null) {
            y += renderLogicGateCard(graphics, page, bp.logicGateType(), x, y, pageW, mouseX, mouseY) + 6;
         } else {
            if (page.imageId != null) {
               int aw = pageW;
               Identifier imgId = Identifier.tryParse(page.imageId);
               if (imgId != null) {
                  int destW = Math.min(page.imageWidth, aw - 4);
                  int destH = Math.max(12, Math.min(44, page.imageHeight * destW / Math.max(1, page.imageWidth)));
                  int ix = x + (aw - destW) / 2;
                  drawArtworkFrame(graphics, ix, y, destW, destH);
                  blitTex(graphics, imgId, ix, y, 0, 0, destW, destH, destW, destH);
                  y += destH + 6;
               }
            }
            if (bp.oreCard() != null) {
               y += renderOreFieldCard(graphics, bp.oreCard(), x, y, pageW) + 6;
            }
         }
      } else {
         if (isLeftPage) {
            boolean backHov = mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 14;
            blitWidget(graphics, x, y, backHov ? 114 : 96, 0, 18, 14);
            if (backHov) {
               hoveredUiTooltip = Component.translatable(history.isEmpty() ? "compendium.ui.back_index" : "compendium.ui.return_prev").getString();
            }
            clickBoxes.add(new HitBox(x, y, 18, 16, this::goBack));
         }
         String header = bp.fullIllustration() != null
            ? "Visual Guide"
            : (!bp.recipes().isEmpty() && bp.lines().isEmpty()
               ? Component.translatable("compendium.recipe").getString()
               : localizedPageTitleText(page.title));
         int hw = this.font.width(header);
         drawText(graphics, Component.literal(header), x + (pageW - hw) / 2, y + 1, INK_MUTED);
         y += 11;
         drawDivider(graphics, x, y, pageW);
         y += 7;
      }

      if (bp.fullIllustration() != null) {
         String illusPath = bp.fullIllustration();
         IllusSpec spec = illustrationSpec(illusPath);
         Identifier illusId = Identifier.fromNamespaceAndPath("useful_ores", illusPath);
         int availH = Math.max(80, pageBottom - y - 2);
         int boxW = pageW - 2;
         int boxX = x + 1;
         int textPadW = Math.max(40, boxW - 10);

         List<String> titleLines = wrapPlainText(spec.title(), textPadW);
         List<String> capLines = new ArrayList<>();
         if (!spec.cap1().isEmpty()) capLines.addAll(wrapPlainText(spec.cap1(), textPadW));
         if (!spec.cap2().isEmpty()) capLines.addAll(wrapPlainText(spec.cap2(), textPadW));

         int titleH = Math.max(14, titleLines.size() * 10 + 4);
         int capH = Math.max(16, capLines.size() * 10 + 6);
         int hintH = 10;
         int maxImgH = Math.max(54, availH - titleH - capH - hintH - 8);
         int destW = boxW;
         int destH = 448 * destW / 608;
         if (destH > maxImgH) {
            destH = maxImgH;
            destW = 608 * destH / 448;
         }
         int totalH = titleH + 2 + destH + 3 + capH + hintH;
         int iy = y + Math.max(0, (availH - totalH) / 2);
         int imgX = x + (pageW - destW) / 2;

         graphics.fill(boxX, iy, boxX + boxW, iy + titleH, 0xFF5A3D20);
         graphics.fill(boxX, iy, boxX + boxW, iy + 1, 0xFFC8A055);
         graphics.fill(boxX, iy + titleH - 1, boxX + boxW, iy + titleH, 0xFFC8A055);
         graphics.fill(boxX, iy, boxX + 1, iy + titleH, 0xFF3A2512);
         graphics.fill(boxX + boxW - 1, iy, boxX + boxW, iy + titleH, 0xFF3A2512);
         int ty = iy + 3;
         for (String tl : titleLines) {
            drawText(graphics, Component.literal(tl), boxX + (boxW - this.font.width(tl)) / 2, ty, 0xFFFFF5DC);
            ty += 10;
         }

         int imgY = iy + titleH + 2;
         int frames = spec.cols() * spec.rows();
         if (frames > 1 && spec.frameMs() > 0) {
            int frame = (int) ((System.currentTimeMillis() / spec.frameMs()) % frames);
            int col = frame % spec.cols();
            int row = frame / spec.cols();
            blitTex(graphics, illusId, imgX, imgY, col * destW, row * destH, destW, destH, destW * spec.cols(), destH * spec.rows());
         } else {
            blitTex(graphics, illusId, imgX, imgY, 0, 0, destW, destH, destW, destH);
         }

         boolean hov = mouseX >= imgX && mouseX < imgX + destW && mouseY >= imgY && mouseY < imgY + destH;
         if (hov) {
            graphics.fill(imgX, imgY, imgX + destW, imgY + 2, 0xFFF5D878);
            graphics.fill(imgX, imgY + destH - 2, imgX + destW, imgY + destH, 0xFFF5D878);
            graphics.fill(imgX, imgY, imgX + 2, imgY + destH, 0xFFF5D878);
            graphics.fill(imgX + destW - 2, imgY, imgX + destW, imgY + destH, 0xFFF5D878);
            hoveredUiTooltip = Component.translatable("compendium.ui.click_enlarge").getString();
         }
         clickBoxes.add(new HitBox(imgX, imgY, destW, destH, () -> {
            fullscreenIllustration = illusPath;
            playClickSound();
         }));

         int capY = imgY + destH + 3;
         graphics.fill(boxX, capY, boxX + boxW, capY + capH, 0xFFE8D8B5);
         graphics.fill(boxX, capY, boxX + boxW, capY + 1, 0xFF7A5C38);
         graphics.fill(boxX, capY + capH - 1, boxX + boxW, capY + capH, 0xFF7A5C38);
         graphics.fill(boxX, capY, boxX + 1, capY + capH, 0xFF7A5C38);
         graphics.fill(boxX + boxW - 1, capY, boxX + boxW, capY + capH, 0xFF7A5C38);
         int cy = capY + 4;
         int cap1Count = spec.cap1().isEmpty() ? 0 : wrapPlainText(spec.cap1(), textPadW).size();
         for (int li = 0; li < capLines.size(); li++) {
            String cl = capLines.get(li);
            int colInk = li < cap1Count ? INK_TITLE : INK_MUTED;
            drawText(graphics, Component.literal(cl), boxX + (boxW - this.font.width(cl)) / 2, cy, colInk);
            cy += 10;
         }
         String hint = "Click image to enlarge";
         drawText(graphics, Component.literal(hint), boxX + (boxW - this.font.width(hint)) / 2, capY + capH + 2, INK_MUTED);
         return;
      }

      if (!bp.lines().isEmpty()) {
         int spaceW = this.font.width(" ");
         for (Line line : bp.lines()) {
            if (line.blank()) {
               y += this.font.lineHeight - 1;
               continue;
            }
            int lx = x;
            for (Word word : line.words()) {
               int ww = this.font.width(word.text());
               if (word.isLink()) {
                  boolean hov = mouseX >= lx && mouseX < lx + ww && mouseY >= y && mouseY < y + this.font.lineHeight;
                  int col = hov ? INK_LINK_HOVER : INK_LINK;
                  drawText(graphics, Component.literal(word.text()).withStyle(ChatFormatting.UNDERLINE), lx, y, col);
                  int tc = word.linkChapter();
                  int tp = word.linkPage();
                  clickBoxes.add(new HitBox(lx, y, ww, this.font.lineHeight, () -> openEntry(tc, tp, true)));
               } else {
                  drawText(graphics, Component.literal(word.text()), lx, y, INK_BODY);
               }
               lx += ww + spaceW;
            }
            y += this.font.lineHeight + 2;
         }
         if (!bp.recipes().isEmpty()) {
            y += 4;
         }
      }

      if (!bp.recipes().isEmpty()) {
         for (CompendiumData.Recipe r : bp.recipes()) {
            y += renderRecipeBlueprint(graphics, r, x, y, pageW, mouseX, mouseY) + 5;
         }
      }
   }

   private int renderArmorShowcaseCard(GuiGraphicsExtractor graphics, CompendiumData.Page page, ArmorCardData data,
                                       int x, int y, int width, int mouseX, int mouseY) {
      int cardH = 128;
      int accent = data.accentColor();
      int accentDark = darken(accent, 0.55f);

      graphics.fill(x, y, x + width, y + cardH, 0x58D4BA86);
      graphics.fill(x, y, x + width, y + 1, accentDark);
      graphics.fill(x, y + cardH - 1, x + width, y + cardH, accentDark);
      graphics.fill(x, y, x + 1, y + cardH, accentDark);
      graphics.fill(x + width - 1, y, x + width, y + cardH, accentDark);

      graphics.fill(x + 1, y + 1, x + width - 1, y + 15, accent);
      graphics.fill(x + 1, y + 14, x + width - 1, y + 15, accentDark);
      drawText(graphics, Component.literal(data.material().toUpperCase()), x + 5, y + 4, 0xFFFFF8E6);
      String defBadge = data.totalDefense() + " DEF";
      int bw = this.font.width(defBadge) + 6;
      graphics.fill(x + width - bw - 3, y + 3, x + width - 3, y + 13, 0xAA1A1208);
      drawText(graphics, Component.literal(defBadge), x + width - bw, y + 4, 0xFFFFE078);

      int pieceCount = Math.min(4, page.itemIds.size());
      int slotStep = 34;
      int rowW = pieceCount * slotStep - 10;
      int sx0 = x + Math.max(4, (width - rowW) / 2);
      int sy = y + 19;
      for (int i = 0; i < pieceCount; i++) {
         int sx = sx0 + i * slotStep;
         boolean hov = mouseX >= sx && mouseX < sx + OUTPUT_SLOT && mouseY >= sy && mouseY < sy + OUTPUT_SLOT;
         blitWidget(graphics, sx, sy, hov ? 24 : 0, 40, OUTPUT_SLOT, OUTPUT_SLOT);
         Item it = resolveItem(page.itemIds.get(i));
         if (it != null) {
            ItemStack st = new ItemStack(it);
            drawItem(graphics, st, sx + 4, sy + 4);
            if (hov) hoveredItemStack = st;
         }
      }

      int tx = x + 5;
      int tw = width - 10;
      int ty = y + 47;
      int colDefX = tx + tw - 56;
      int colDurX = tx + tw - 28;
      int tableH = 12 + 4 * 12;

      graphics.fill(tx, ty, tx + tw, ty + tableH, 0x36F6EBD0);
      graphics.fill(tx, ty, tx + tw, ty + 12, 0x528C6B38);
      graphics.fill(tx, ty, tx + tw, ty + 1, accentDark);
      graphics.fill(tx, ty + tableH, tx + tw, ty + tableH + 1, accentDark);
      graphics.fill(tx, ty, tx + 1, ty + tableH, accentDark);
      graphics.fill(tx + tw - 1, ty, tx + tw, ty + tableH, accentDark);
      graphics.fill(colDefX, ty, colDefX + 1, ty + tableH, 0x706B4F28);
      graphics.fill(colDurX, ty, colDurX + 1, ty + tableH, 0x706B4F28);

      drawText(graphics, Component.translatable("compendium.ui.piece"), tx + 4, ty + 2, INK_TITLE);
      drawText(graphics, Component.translatable("compendium.ui.def"), colDefX + 5, ty + 2, INK_TITLE);
      drawText(graphics, Component.translatable("compendium.ui.dur"), colDurX + 4, ty + 2, INK_TITLE);

      String[] pieces = {"Helmet", "Chestplate", "Leggings", "Boots"};
      for (int i = 0; i < 4; i++) {
         int ry = ty + 12 + i * 12;
         if (i % 2 == 1) {
            graphics.fill(tx + 1, ry, tx + tw - 1, ry + 12, 0x248C6B38);
         }
         graphics.fill(tx, ry, tx + tw, ry + 1, 0x557A603B);
         drawText(graphics, Component.literal(pieces[i]), tx + 4, ry + 2, INK_BODY);
         String dStr = "+" + data.defense()[i];
         drawText(graphics, Component.literal(dStr), colDurX - this.font.width(dStr) - 4, ry + 2, 0xFF28589E);
         String rStr = String.valueOf(data.durability()[i]);
         drawText(graphics, Component.literal(rStr), tx + tw - this.font.width(rStr) - 3, ry + 2, INK_TITLE);
      }

      String foot = "Tough " + String.format("%.1f", data.toughness()) + " | KB " + data.kbResist() + "% | Ench " + data.enchantability();
      drawText(graphics, Component.literal(foot), x + (width - this.font.width(foot)) / 2, y + 114, INK_MUTED);
      return cardH;
   }

   private int renderWeaponShowcaseCard(GuiGraphicsExtractor graphics, CompendiumData.Page page, WeaponCardData data,
                                        int x, int y, int width, int mouseX, int mouseY) {
      int cardH = 132;
      int accent = data.accentColor();
      int accentDark = darken(accent, 0.55f);

      graphics.fill(x, y, x + width, y + cardH, 0x58D4BA86);
      graphics.fill(x, y, x + width, y + 1, accentDark);
      graphics.fill(x, y + cardH - 1, x + width, y + cardH, accentDark);
      graphics.fill(x, y, x + 1, y + cardH, accentDark);
      graphics.fill(x + width - 1, y, x + width, y + cardH, accentDark);

      graphics.fill(x + 1, y + 1, x + width - 1, y + 15, accent);
      graphics.fill(x + 1, y + 14, x + width - 1, y + 15, accentDark);
      drawText(graphics, Component.literal(data.material().toUpperCase()), x + 5, y + 4, 0xFFFFF8E6);
      String durBadge = data.durability() + " DUR";
      int bw = this.font.width(durBadge) + 6;
      graphics.fill(x + width - bw - 3, y + 3, x + width - 3, y + 13, 0xAA1A1208);
      drawText(graphics, Component.literal(durBadge), x + width - bw, y + 4, 0xFFFFE078);

      int count = Math.min(5, page.itemIds.size());
      int step = 28;
      int rowW = count * step - 4;
      int sx0 = x + Math.max(4, (width - rowW) / 2);
      int sy = y + 19;
      for (int i = 0; i < count; i++) {
         int sx = sx0 + i * step;
         boolean hov = mouseX >= sx && mouseX < sx + OUTPUT_SLOT && mouseY >= sy && mouseY < sy + OUTPUT_SLOT;
         blitWidget(graphics, sx, sy, hov ? 24 : 0, 40, OUTPUT_SLOT, OUTPUT_SLOT);
         Item it = resolveItem(page.itemIds.get(i));
         if (it != null) {
            ItemStack st = new ItemStack(it);
            drawItem(graphics, st, sx + 4, sy + 4);
            if (hov) hoveredItemStack = st;
         }
      }

      int tx = x + 5;
      int tw = width - 10;
      int ty = y + 46;
      int colDmgX = tx + tw - 54;
      int colSpdX = tx + tw - 26;
      int tableH = 12 + 5 * 11;

      graphics.fill(tx, ty, tx + tw, ty + tableH, 0x36F6EBD0);
      graphics.fill(tx, ty, tx + tw, ty + 12, 0x528C6B38);
      graphics.fill(tx, ty, tx + tw, ty + 1, accentDark);
      graphics.fill(tx, ty + tableH, tx + tw, ty + tableH + 1, accentDark);
      graphics.fill(tx, ty, tx + 1, ty + tableH, accentDark);
      graphics.fill(tx + tw - 1, ty, tx + tw, ty + tableH, accentDark);
      graphics.fill(colDmgX, ty, colDmgX + 1, ty + tableH, 0x706B4F28);
      graphics.fill(colSpdX, ty, colSpdX + 1, ty + tableH, 0x706B4F28);

      drawText(graphics, Component.translatable("compendium.ui.tool"), tx + 4, ty + 2, INK_TITLE);
      drawText(graphics, Component.translatable("compendium.ui.dmg"), colDmgX + 4, ty + 2, INK_TITLE);
      drawText(graphics, Component.translatable("compendium.ui.spd"), colSpdX + 4, ty + 2, INK_TITLE);

      String[] names = {"Sword", "Pickaxe", "Axe", "Shovel", "Hoe"};
      for (int i = 0; i < 5; i++) {
         int ry = ty + 12 + i * 11;
         if (i % 2 == 1) {
            graphics.fill(tx + 1, ry, tx + tw - 1, ry + 11, 0x248C6B38);
         }
         graphics.fill(tx, ry, tx + tw, ry + 1, 0x557A603B);
         drawText(graphics, Component.literal(names[i]), tx + 4, ry + 2, INK_BODY);
         int barX = tx + 46;
         int barW = Math.max(12, colDmgX - barX - 4);
         float fill = Math.min(1.0f, data.damages()[i] / 24.0f);
         graphics.fill(barX, ry + 4, barX + barW, ry + 7, 0x457D6344);
         graphics.fill(barX, ry + 4, barX + Math.max(2, (int) (barW * fill)), ry + 7, accent);
         String dStr = String.format("%.1f", data.damages()[i]);
         drawText(graphics, Component.literal(dStr), colSpdX - this.font.width(dStr) - 3, ry + 2, INK_TITLE);
         String sStr = String.format("%.1f", data.speeds()[i]);
         drawText(graphics, Component.literal(sStr), tx + tw - this.font.width(sStr) - 3, ry + 2, INK_MUTED);
      }

      String foot = "Mine " + String.format("%.1f", data.miningSpeed()) + " | +" + String.format("%.1f", data.damageBonus()) + " | Ench " + data.enchantability();
      drawText(graphics, Component.literal(foot), x + (width - this.font.width(foot)) / 2, y + 119, INK_MUTED);
      return cardH;
   }

   private int renderOreFieldCard(GuiGraphicsExtractor graphics, OreCardData data, int x, int y, int width) {
      int cardH = 56;
      int accent = data.accentColor();
      drawParchmentCard(graphics, x, y, width, cardH, false);
      graphics.fill(x + 1, y + 1, x + width - 1, y + 13, 0x389E7C44);

      String dimBadge = data.dimension();
      drawText(graphics, Component.literal(dimBadge), x + 5, y + 3, INK_TITLE);
      if (!data.tier().isEmpty()) {
         String tBadge = data.tier() + " Tier";
         drawText(graphics, Component.literal(tBadge), x + width - this.font.width(tBadge) - 5, y + 3, accent);
      }

      int gx = x + 6;
      int gy = y + 18;
      int gw = width - 12;
      graphics.fill(gx, gy, gx + gw, gy + 8, 0x557A603B);
      float minNorm = Math.max(0f, Math.min(1f, (data.yMin() + 64) / 192.0f));
      float maxNorm = Math.max(minNorm + 0.04f, Math.min(1f, (data.yMax() + 64) / 192.0f));
      int bx0 = gx + (int) (gw * minNorm);
      int bx1 = gx + Math.max(bx0 - gx + 4, (int) (gw * maxNorm));
      graphics.fill(bx0, gy + 1, Math.min(gx + gw, bx1), gy + 7, accent);
      String yLbl = "Y " + data.yMin() + " to " + data.yMax();
      drawText(graphics, Component.literal(yLbl), x + 6, gy + 10, INK_BODY);
      if (data.veinSize() > 0) {
         String vLbl = "Vein " + data.veinSize() + " (" + data.veinsPerChunk() + "/ch)";
         drawText(graphics, Component.literal(vLbl), x + width - this.font.width(vLbl) - 6, gy + 10, INK_MUTED);
      }

      if (data.durability() > 0) {
         String stats = "Dur " + data.durability() + " | Spd " + String.format("%.1f", data.miningSpeed()) + " | +" + String.format("%.0f", data.attackDamage());
         drawText(graphics, Component.literal(stats), x + (width - this.font.width(stats)) / 2, y + 42, INK_BADGE);
      }
      return cardH;
   }

   private int renderPickaxeTierTable(GuiGraphicsExtractor graphics, int x, int y, int width, int mouseX, int mouseY) {
      int cardH = 138;
      drawParchmentCard(graphics, x, y, width, cardH, false);
      graphics.fill(x + 1, y + 1, x + width - 1, y + 13, 0x488B6528);
      drawText(graphics, Component.translatable("compendium.ui.tier"), x + 5, y + 3, INK_TITLE);
      drawText(graphics, Component.translatable("compendium.ui.pickaxes_hover"), x + 36, y + 3, INK_TITLE);

      String[] labels = {"T1", "T2", "T3", "T4", "T5"};
      int[] colors = {0xFF9E7444, 0xFF7D7D7D, 0xFFB8B8C0, 0xFF38A8B8, 0xFF6B3E9E};
      String[][] tierItems = {
         {"minecraft:wooden_pickaxe", "minecraft:golden_pickaxe"},
         {"minecraft:stone_pickaxe", "useful_ores:zephyrite_pickaxe"},
         {"minecraft:iron_pickaxe", "useful_ores:argentite_pickaxe", "useful_ores:phosgene_pickaxe", "useful_ores:fulgurite_pickaxe", "useful_ores:osmium_pickaxe", "useful_ores:sperrylite_pickaxe", "useful_ores:scheelite_pickaxe"},
         {"minecraft:diamond_pickaxe", "useful_ores:chromite_pickaxe", "useful_ores:ilmenite_pickaxe", "useful_ores:painite_pickaxe"},
         {"minecraft:netherite_pickaxe", "useful_ores:nyxium_pickaxe", "useful_ores:arcanite_pickaxe", "useful_ores:solarite_pickaxe", "useful_ores:enderium_pickaxe", "useful_ores:voidshard_pickaxe", "useful_ores:subspace_pickaxe", "useful_ores:lonsdaleite_pickaxe"}
      };

      for (int i = 0; i < 5; i++) {
         int ry = y + 15 + i * 20;
         if (i % 2 == 1) {
            graphics.fill(x + 2, ry, x + width - 2, ry + 19, 0x248C6B38);
         }
         graphics.fill(x + 2, ry, x + width - 2, ry + 1, 0x457A603B);
         graphics.fill(x + 3, ry + 2, x + 21, ry + 17, colors[i]);
         drawText(graphics, Component.literal(labels[i]), x + 6, ry + 6, 0xFFFFF8E6);

         String[] picks = tierItems[i];
         int availW = width - 28;
         int step = picks.length <= 1 ? 18 : Math.min(17, Math.max(12, (availW - 16) / (picks.length - 1)));
         for (int j = 0; j < picks.length; j++) {
            int ix = x + 25 + j * step;
            int iy = ry + 2;
            Item it = resolveItem(picks[j]);
            if (it != null) {
               ItemStack st = new ItemStack(it);
               drawItem(graphics, st, ix, iy);
               if (mouseX >= ix && mouseX < ix + 16 && mouseY >= iy && mouseY < iy + 16) {
                  hoveredItemStack = st;
               }
            }
         }
      }

      int spY = y + 116;
      graphics.fill(x + 2, spY, x + width - 2, spY + 1, 0x706B4F28);
      graphics.fill(x + 2, spY + 1, x + width - 2, y + cardH - 2, 0x356B3E9E);
      Item voidPick = resolveItem("useful_ores:voidshard_pickaxe");
      Item ped = resolveItem("useful_ores:ancient_pedestal");
      if (voidPick != null) {
         ItemStack st = new ItemStack(voidPick);
         drawItem(graphics, st, x + 5, spY + 3);
         if (mouseX >= x + 5 && mouseX < x + 21 && mouseY >= spY + 3 && mouseY < spY + 19) hoveredItemStack = st;
      }
      drawText(graphics, Component.literal("->"), x + 24, spY + 7, INK_TITLE);
      if (ped != null) {
         ItemStack st = new ItemStack(ped);
         drawItem(graphics, st, x + 39, spY + 3);
         if (mouseX >= x + 39 && mouseX < x + 55 && mouseY >= spY + 3 && mouseY < spY + 19) hoveredItemStack = st;
      }
      drawText(graphics, Component.translatable("compendium.ui.only_voidshard"), x + 59, spY + 7, INK_TITLE);
      return cardH;
   }

   private String logicGateTypeFor(String title) {
      if (title == null) return null;
      return switch (title) {
         case "AND Gate" -> "AND";
         case "OR Gate" -> "OR";
         case "NOT Gate" -> "NOT";
         case "XOR Gate" -> "XOR";
         case "NAND Gate" -> "NAND";
         case "NOR Gate" -> "NOR";
         default -> null;
      };
   }

   private boolean evalLogicGate(String gate, boolean a, boolean b) {
      return switch (gate) {
         case "AND" -> a && b;
         case "OR" -> a || b;
         case "NOT" -> !a;
         case "XOR" -> a ^ b;
         case "NAND" -> !(a && b);
         case "NOR" -> !(a || b);
         default -> false;
      };
   }

   private int renderLogicGateCard(GuiGraphicsExtractor graphics, CompendiumData.Page page, String gate,
                                   int x, int y, int width, int mouseX, int mouseY) {
      int cardH = 88;
      drawParchmentCard(graphics, x, y, width, cardH, false);
      graphics.fill(x + 1, y + 1, x + width - 1, y + 13, 0x459A2E2E);
      drawText(graphics, Component.literal(gate + " LOGIC CIRCUIT"), x + 5, y + 3, 0xFFFFF8E6);

      boolean isNot = gate.equals("NOT");
      int totalStates = isNot ? 2 : 4;
      int step = (int) ((System.currentTimeMillis() / 1100L) % totalStates);
      boolean inA = isNot ? (step == 1) : ((step & 2) != 0);
      boolean inB = !isNot && ((step & 1) != 0);
      boolean out = evalLogicGate(gate, inA, inB);

      int diagW = 76;
      int cx = x + diagW / 2 + 2;
      int cy = y + 48;
      int wireOn = 0xFFE63024;
      int wireOff = 0xFF6B4C38;

      graphics.fill(cx - 2, y + 20, cx + 2, cy - 8, out ? wireOn : wireOff);
      graphics.fill(cx - 5, y + 17, cx + 5, y + 23, out ? 0xFFFFD84A : 0xFF5A4532);
      drawText(graphics, Component.literal(out ? "1" : "0"), cx + 8, y + 17, out ? 0xFFC62828 : INK_MUTED);

      graphics.fill(x + 12, cy - 2, cx - 8, cy + 2, inA ? wireOn : wireOff);
      graphics.fill(x + 6, cy - 5, x + 14, cy + 5, inA ? wireOn : 0xFF5A4532);
      drawText(graphics, Component.literal("A"), x + 7, cy - 15, INK_TITLE);

      if (!isNot) {
         graphics.fill(cx + 8, cy - 2, x + diagW - 8, cy + 2, inB ? wireOn : wireOff);
         graphics.fill(x + diagW - 10, cy - 5, x + diagW - 2, cy + 5, inB ? wireOn : 0xFF5A4532);
         drawText(graphics, Component.literal("B"), x + diagW - 9, cy - 15, INK_TITLE);
      }

      blitWidget(graphics, cx - 12, cy - 12, 0, 40, OUTPUT_SLOT, OUTPUT_SLOT);
      String gateKey = gate.toLowerCase(java.util.Locale.ROOT);
      Identifier gateTex = Identifier.fromNamespaceAndPath("useful_ores", "textures/gui/compendium/gate_" + gateKey + "_" + (out ? "on" : "off") + ".png");
      blitTex(graphics, gateTex, cx - 8, cy - 8, 0, 0, 16, 16, 16, 16);
      Item gateItem = resolveItem(primaryIconForPage(page));
      if (gateItem != null && mouseX >= cx - 12 && mouseX < cx + 12 && mouseY >= cy - 12 && mouseY < cy + 12) {
         hoveredItemStack = new ItemStack(gateItem);
      }
      drawText(graphics, Component.translatable("compendium.ui.one_tick"), cx - 14, y + 73, INK_MUTED);

      int tx = x + diagW + 4;
      int tw = width - diagW - 9;
      int ty = y + 18;
      int rowH = 12;
      int th = 12 + totalStates * rowH;

      graphics.fill(tx, ty, tx + tw, ty + th, 0x38F6EBD0);
      graphics.fill(tx, ty, tx + tw, ty + 12, 0x528C6B38);
      graphics.fill(tx, ty, tx + tw, ty + 1, 0xFF6B4F28);
      graphics.fill(tx, ty + th, tx + tw, ty + th + 1, 0xFF6B4F28);
      graphics.fill(tx, ty, tx + 1, ty + th, 0xFF6B4F28);
      graphics.fill(tx + tw - 1, ty, tx + tw, ty + th, 0xFF6B4F28);

      if (isNot) {
         int mid = tx + tw / 2;
         graphics.fill(mid, ty, mid + 1, ty + th, 0x706B4F28);
         drawText(graphics, Component.literal("IN"), tx + 8, ty + 2, INK_TITLE);
         drawText(graphics, Component.translatable("compendium.ui.out"), mid + 6, ty + 2, INK_TITLE);
         for (int r = 0; r < 2; r++) {
            int ry = ty + 12 + r * rowH;
            boolean active = (r == step);
            if (active) graphics.fill(tx + 1, ry, tx + tw - 1, ry + rowH, 0x66E6B84C);
            graphics.fill(tx, ry, tx + tw, ry + 1, 0x557A603B);
            boolean ra = (r == 1);
            boolean rq = evalLogicGate(gate, ra, false);
            drawText(graphics, Component.literal(ra ? "1" : "0"), tx + 12, ry + 2, INK_BODY);
            drawText(graphics, Component.literal(rq ? "1" : "0"), mid + 12, ry + 2, rq ? 0xFFC62828 : INK_MUTED);
         }
      } else {
         int c1 = tx + tw / 3;
         int c2 = tx + (tw * 2) / 3;
         graphics.fill(c1, ty, c1 + 1, ty + th, 0x706B4F28);
         graphics.fill(c2, ty, c2 + 1, ty + th, 0x706B4F28);
         drawText(graphics, Component.literal("A"), tx + 7, ty + 2, INK_TITLE);
         drawText(graphics, Component.literal("B"), c1 + 7, ty + 2, INK_TITLE);
         drawText(graphics, Component.literal("Q"), c2 + 7, ty + 2, INK_TITLE);
         for (int r = 0; r < 4; r++) {
            int ry = ty + 12 + r * rowH;
            boolean active = (r == step);
            if (active) graphics.fill(tx + 1, ry, tx + tw - 1, ry + rowH, 0x66E6B84C);
            graphics.fill(tx, ry, tx + tw, ry + 1, 0x557A603B);
            boolean ra = (r & 2) != 0;
            boolean rb = (r & 1) != 0;
            boolean rq = evalLogicGate(gate, ra, rb);
            drawText(graphics, Component.literal(ra ? "1" : "0"), tx + 7, ry + 2, INK_BODY);
            drawText(graphics, Component.literal(rb ? "1" : "0"), c1 + 7, ry + 2, INK_BODY);
            drawText(graphics, Component.literal(rq ? "1" : "0"), c2 + 7, ry + 2, rq ? 0xFFC62828 : INK_MUTED);
         }
      }
      return cardH;
   }

   private record IllusSpec(String title, String cap1, String cap2, int cols, int rows, int frameMs) {}

   private IllusSpec illustrationSpec(String path) {
      return switch (path) {
         case "textures/gui/compendium/illus_relay_single.png" ->
            new IllusSpec("Relay: Single Mode", "Flat side = Input/Output Port", "R-Click Relay A then B (<= 100b)", 1, 1, 0);
         case "textures/gui/compendium/illus_relay_mod_clock.png" ->
            new IllusSpec("Mod Clock -> Relay", "Route Clock through a Repeater", "Clean pulses into Relay port", 6, 6, 175);
         case "textures/gui/compendium/illus_relay_multi_clock.png" ->
            new IllusSpec("Clock + Multi Mode", "Vanilla Clock -> Repeater -> Hub", "1 MULTI Relay powers 6 receivers", 6, 6, 167);
         case "textures/gui/compendium/illus_relay_connection.png" ->
            new IllusSpec("Connection Mode (Chain)", "Relays bridge long chains", "Shift+R-Click cycles relay mode", 6, 5, 105);
         case "textures/gui/compendium/illus_relay_multi_input_or.png" ->
            new IllusSpec("Multi-Input: OR Logic", "Powered if ANY sender is ON", "Shift+R-Click receiver to cycle", 6, 5, 140);
         case "textures/gui/compendium/illus_relay_multi_input_and.png" ->
            new IllusSpec("Multi-Input: AND Logic", "Powered only if ALL senders ON", "Great for dual-switch locks", 6, 5, 140);
         case "textures/gui/compendium/illus_relay_multi_input_latest.png" ->
            new IllusSpec("Multi-Input: LATEST", "Follows last changed sender", "Ideal for 2-way toggle switches", 6, 6, 175);
         case "textures/gui/compendium/illus_crashed_meteorite.png" ->
            new IllusSpec("Crashed Meteorite", "Surface crater (~1 / 81 chunks)", "6 Lonsdaleite pockets + Core", 1, 1, 0);
         case "textures/gui/compendium/illus_ancient_pedestal_chamber.png" ->
            new IllusSpec("Ancient Pedestal Chamber", "Hollow obsidian sphere (~1/300)", "Only Voidshard Pickaxe breaks it", 1, 1, 0);
         case "textures/gui/compendium/illus_ancient_pedestal.png" ->
            new IllusSpec("Ancient Pedestal", "R-Click with Nyxiumnite Staff", "Uncraftable; Voidshard to mine", 1, 1, 0);
         case "textures/gui/compendium/illus_enderium_rail.png" ->
            new IllusSpec("Enderium Rail", "R-Click Rail A -> B (<= 100b)", "Shift+R-Click empty hand = Flip", 1, 1, 0);
         case "textures/gui/compendium/illus_solarite_furnace.png" ->
            new IllusSpec("Solarite Furnace (2x2x2)", "Smelts 5x faster than Blast", "Needs sunlight or Solar Battery", 1, 1, 0);
         case "textures/gui/compendium/illus_fulgurite_electric_trap.png" ->
            new IllusSpec("Fulgurite Electric Trap", "Lightning unlocks; Ingot upgrades", "Redstone turns electric field OFF", 1, 1, 0);
         case "textures/gui/compendium/illus_nyxium_dark_barrier.png" ->
            new IllusSpec("Nyxium Dark Barrier", "High-durability forcefield wall", "Dark Core + Nyxium + Arcanite", 1, 1, 0);
         default ->
            new IllusSpec("Visual Guide", "", "", 1, 1, 0);
      };
   }

   private List<String> illustrationsForPage(String title) {
      if (title == null) return List.of();
      return switch (title) {
         case "Wireless Redstone Relay" -> List.of(
            "textures/gui/compendium/illus_relay_single.png",
            "textures/gui/compendium/illus_relay_mod_clock.png",
            "textures/gui/compendium/illus_relay_multi_clock.png",
            "textures/gui/compendium/illus_relay_connection.png",
            "textures/gui/compendium/illus_relay_multi_input_or.png",
            "textures/gui/compendium/illus_relay_multi_input_and.png",
            "textures/gui/compendium/illus_relay_multi_input_latest.png"
         );
         case "Crashed Meteorite" -> List.of("textures/gui/compendium/illus_crashed_meteorite.png");
         case "Ancient Pedestal Chamber" -> List.of("textures/gui/compendium/illus_ancient_pedestal_chamber.png");
         case "Ancient Pedestal" -> List.of("textures/gui/compendium/illus_ancient_pedestal.png");
         case "Enderium Rail" -> List.of("textures/gui/compendium/illus_enderium_rail.png");
         case "Solarite Furnace" -> List.of("textures/gui/compendium/illus_solarite_furnace.png");
         case "Fulgurite Electric Trap" -> List.of("textures/gui/compendium/illus_fulgurite_electric_trap.png");
         case "Nyxium Dark Barrier" -> List.of("textures/gui/compendium/illus_nyxium_dark_barrier.png");
         default -> List.of();
      };
   }

   private void drawStatBar(GuiGraphicsExtractor graphics, int x, int y, int width, String label, String value, float ratio, int barCol) {
      drawText(graphics, Component.literal(label), x, y, INK_BODY);
      int valW = this.font.width(value);
      drawText(graphics, Component.literal(value), x + width - valW, y, INK_TITLE);
      int barX = x + 56;
      int barW = Math.max(20, width - 56 - valW - 6);
      graphics.fill(barX, y + 2, barX + barW, y + 7, 0x557A603B);
      int fillW = Math.max(2, (int) (barW * Math.max(0f, Math.min(1f, ratio))));
      graphics.fill(barX, y + 2, barX + fillW, y + 7, barCol);
      graphics.fill(barX, y + 2, barX + fillW, y + 3, lighten(barCol, 0.25f));
   }

   private int renderRecipeBlueprint(GuiGraphicsExtractor graphics, CompendiumData.Recipe recipe,
                                     int x, int y, int width, int mouseX, int mouseY) {
      int cardH = recipeCardHeight(recipe);
      drawParchmentCard(graphics, x, y, width, cardH, false);

      String outName = labelForItem(recipe.outputItemId);
      String badge = switch (recipe.type) {
         case CRAFTING -> "CRAFT";
         case SMELTING -> "SMELT";
         case BREWING -> "BREW";
      };
      int bw = this.font.width(badge) + 6;
      int maxNameW = Math.max(30, width - bw - 10);
      List<String> nameLines = wrapPlainText(outName, maxNameW);
      int hdrH = nameLines.size() > 1 ? 13 + this.font.lineHeight : 13;

      graphics.fill(x + 1, y + 1, x + width - 1, y + hdrH, 0x389E7C44);
      int ny = y + 3;
      for (int li = 0; li < Math.min(2, nameLines.size()); li++) {
         drawText(graphics, Component.literal(nameLines.get(li)), x + 5, ny, INK_TITLE);
         ny += this.font.lineHeight;
      }
      graphics.fill(x + width - bw - 3, y + 2, x + width - 3, y + 12, 0x558B6528);
      drawText(graphics, Component.literal(badge), x + width - bw, y + 3, INK_BADGE);

      int bodyY = y + hdrH + 2;

      if (recipe.type == CompendiumData.Recipe.Type.SMELTING) {
         int totalW = 18 + 12 + 24 + 12 + OUTPUT_SLOT;
         int sx = x + Math.max(6, (width - totalW) / 2);
         drawInteractiveSlot(graphics, recipe.smeltingInput, sx, bodyY + 1, mouseX, mouseY);
         boolean bright = ((System.currentTimeMillis() / 320L) % 2) == 0;
         blitWidget(graphics, sx + 2, bodyY + 20, bright ? 86 : 72, 20, 14, 14);
         drawInteractiveSlot(graphics, "minecraft:coal", sx, bodyY + 35, mouseX, mouseY);

         int ax = sx + 18 + 12;
         int ay = bodyY + 18;
         blitWidget(graphics, ax, ay, 24, 20, 24, 16);
         int prog = (int) ((System.currentTimeMillis() / 95L) % 25L);
         if (prog > 0) {
            blitWidget(graphics, ax, ay, 48, 20, prog, 16);
         }

         drawOutputSlot(graphics, recipe.outputItemId, recipe.outputCount, ax + 24 + 12, bodyY + 14, mouseX, mouseY);
      } else if (recipe.type == CompendiumData.Recipe.Type.BREWING) {
         int bx = x + Math.max(1, (width - BREW_TEX_W) / 2);
         int by = bodyY;
         blitTex(graphics, BOOK_BREWING_TEXTURE, bx, by, 0, 0, BREW_TEX_W, BREW_BASE_H, BREW_TEX_W, BREW_TEX_H);
         blitTex(graphics, BOOK_BREWING_TEXTURE, bx + 50, by + 36, 28, 75, 18, 4, BREW_TEX_W, BREW_TEX_H);

         int brewFill = (int) ((System.currentTimeMillis() / 75L) % 29L);
         if (brewFill > 0) {
            blitTex(graphics, BOOK_BREWING_TEXTURE, bx + 87, by + 8, 0, 75, 9, brewFill, BREW_TEX_W, BREW_TEX_H);
         }
         int bubH = BUBBLE_STEPS[(int) ((System.currentTimeMillis() / 130L) % BUBBLE_STEPS.length)];
         if (bubH > 0) {
            blitTex(graphics, BOOK_BREWING_TEXTURE, bx + 53, by + 6 + (29 - bubH), 12, 75 + (29 - bubH), 12, bubH, BREW_TEX_W, BREW_TEX_H);
         }

         placeBrewItem(graphics, BLAZE_POWDER, bx + 6, by + 8, mouseX, mouseY);
         placeBrewItem(graphics, recipe.brewingIngredient, bx + 68, by + 8, mouseX, mouseY);

         int ox = bx + 130;
         int oy = by + 28;

         VialCycleFrame cycle = vialCycleFor(recipe);
         if (cycle != null) {
            if (cycle.bottleStacks().size() == 3) {
               placeBrewStack(graphics, cycle.bottleStacks().get(0), null, bx + 45, by + 42, mouseX, mouseY);
               placeBrewStack(graphics, cycle.bottleStacks().get(1), null, bx + 68, by + 49, mouseX, mouseY);
               placeBrewStack(graphics, cycle.bottleStacks().get(2), null, bx + 91, by + 42, mouseX, mouseY);
            } else {
               placeBrewStack(graphics, cycle.bottleStacks().get(0), null, bx + 68, by + 49, mouseX, mouseY);
            }
            placeBrewStack(graphics, cycle.outputStack(), null, ox, oy, mouseX, mouseY);
         } else {
            if (nonNullBottleCount(recipe.brewingBottles) == 3) {
               placeBrewItem(graphics, recipe.brewingBottles[0], bx + 45, by + 42, mouseX, mouseY);
               placeBrewItem(graphics, recipe.brewingBottles[1], bx + 68, by + 49, mouseX, mouseY);
               placeBrewItem(graphics, recipe.brewingBottles[2], bx + 91, by + 42, mouseX, mouseY);
            } else {
               for (String b : recipe.brewingBottles) {
                  if (b != null) {
                     placeBrewItem(graphics, b, bx + 68, by + 49, mouseX, mouseY);
                     break;
                  }
               }
            }
            placeBrewItem(graphics, recipe.outputItemId, ox, oy, mouseX, mouseY);
         }
      } else {
         int gridW = RECIPE_CELL * 3;
         int totalW = gridW + 8 + 24 + 8 + OUTPUT_SLOT;
         int gx = x + Math.max(4, (width - totalW) / 2);
         for (int i = 0; i < 9; i++) {
            int col = i % 3;
            int row = i / 3;
            drawInteractiveSlot(graphics, recipe.grid[i], gx + col * RECIPE_CELL, bodyY + row * RECIPE_CELL, mouseX, mouseY);
         }
         int ax = gx + gridW + 8;
         int ay = bodyY + RECIPE_CELL + 1;
         blitWidget(graphics, ax, ay, 0, 20, 24, 16);

         drawOutputSlot(graphics, recipe.outputItemId, recipe.outputCount, ax + 24 + 8, bodyY + RECIPE_CELL - 3, mouseX, mouseY);
      }

      return cardH;
   }

   private ItemStack makeDisplayStack(String itemId, int count) {
      if (itemId == null) return ItemStack.EMPTY;
      Item item = resolveItem(itemId);
      if (item == null) return ItemStack.EMPTY;
      ItemStack stack = new ItemStack(item, Math.max(1, count));
      if (isPotionCycleItem(itemId)) {
         applyRotatingPotion(stack);
      }
      return stack;
   }

   private static boolean isPotionCycleItem(String itemId) {
      return "minecraft:potion".equals(itemId)
         || "minecraft:splash_potion".equals(itemId)
         || "minecraft:lingering_potion".equals(itemId)
         || "useful_ores:phosgene_potion_powder".equals(itemId)
         || "useful_ores:sperrylite_catalytic_vial".equals(itemId)
         || "useful_ores:sperrylite_catalytic_vial_splash".equals(itemId)
         || "useful_ores:sperrylite_catalytic_vial_lingering".equals(itemId);
   }

   private void placeBrewItem(GuiGraphicsExtractor graphics, String itemId, int x, int y, int mouseX, int mouseY) {
      placeBrewStack(graphics, makeDisplayStack(itemId, 1), itemId, x, y, mouseX, mouseY);
   }

   private void placeBrewStack(GuiGraphicsExtractor graphics, ItemStack stack, String itemId, int x, int y, int mouseX, int mouseY) {
      if (stack == null || stack.isEmpty()) return;
      drawItem(graphics, stack, x + 1, y + 1);
      boolean hov = mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18;
      if (hov) {
         hoveredItemStack = stack;
      }
      int[] target = itemId != null ? itemToPage.get(itemId) : null;
      if (target != null && (target[0] != chapterIndex || target[1] != pageIndex)) {
         int tc = target[0], tp = target[1];
         clickBoxes.add(new HitBox(x, y, 18, 18, () -> openEntry(tc, tp, true)));
      }
   }

   private void drawInteractiveSlot(GuiGraphicsExtractor graphics, String itemId, int x, int y, int mouseX, int mouseY) {
      drawInteractiveSlotStack(graphics, makeDisplayStack(itemId, 1), itemId, x, y, mouseX, mouseY);
   }

   private void drawInteractiveSlotStack(GuiGraphicsExtractor graphics, ItemStack stack, String itemId,
                                         int x, int y, int mouseX, int mouseY) {
      int[] target = itemId != null ? itemToPage.get(itemId) : null;
      boolean clickable = target != null && (target[0] != chapterIndex || target[1] != pageIndex);
      boolean hov = mouseX >= x && mouseX < x + RECIPE_CELL && mouseY >= y && mouseY < y + RECIPE_CELL;
      int u = hov ? 66 : (clickable ? 84 : 48);
      blitWidget(graphics, x, y, u, 40, 18, 18);
      if (stack != null && !stack.isEmpty()) {
         drawItem(graphics, stack, x + 1, y + 1);
         if (hov) {
            hoveredItemStack = stack;
         }
         if (clickable) {
            int tc = target[0];
            int tp = target[1];
            clickBoxes.add(new HitBox(x, y, RECIPE_CELL, RECIPE_CELL, () -> openEntry(tc, tp, true)));
         }
      }
   }

   private void drawOutputSlot(GuiGraphicsExtractor graphics, String itemId, int count, int x, int y, int mouseX, int mouseY) {
      drawOutputSlotStack(graphics, makeDisplayStack(itemId, count), x, y, mouseX, mouseY);
   }

   private void drawOutputSlotStack(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, int mouseX, int mouseY) {
      boolean hov = mouseX >= x && mouseX < x + OUTPUT_SLOT && mouseY >= y && mouseY < y + OUTPUT_SLOT;
      blitWidget(graphics, x, y, hov ? 24 : 0, 40, OUTPUT_SLOT, OUTPUT_SLOT);
      if (stack != null && !stack.isEmpty()) {
         drawItem(graphics, stack, x + 4, y + 4);
         if (stack.getCount() > 1) {
            drawItemDecorations(graphics, stack, x + 4, y + 4);
         }
         if (hov) {
            hoveredItemStack = stack;
         }
      }
   }

   private void renderChartSpread(GuiGraphicsExtractor graphics, CompendiumData.Page page, int mouseX, int mouseY) {
      chartIndex = Math.max(0, Math.min(chartIndex, page.charts.size() - 1));
      int y = pageTop;

      boolean backHov = mouseX >= leftX && mouseX < leftX + 18 && mouseY >= y && mouseY < y + 14;
      blitWidget(graphics, leftX, y + 1, backHov ? 114 : 96, 0, 18, 14);
      if (backHov) hoveredUiTooltip = Component.translatable("compendium.ui.back_index").getString();
      clickBoxes.add(new HitBox(leftX, y, 18, 16, this::goBack));

      drawText(graphics, localizedPageTitle(page.title), leftX + 22, y + 4, INK_TITLE);
      y += 18;
      drawDivider(graphics, leftX, y, pageW);
      y += 10;

      drawText(graphics, Component.translatable("compendium.ui.select_dimension"), leftX + 2, y, INK_MUTED);
      y += 14;

      for (int i = 0; i < page.charts.size() && i < CHART_DIM_LABELS.length; i++) {
         int idx = i;
         boolean active = (i == chartIndex);
         int cy = y + i * 32;
         boolean hov = mouseX >= leftX && mouseX < leftX + pageW && mouseY >= cy && mouseY < cy + 26;
         drawParchmentCard(graphics, leftX, cy, pageW, 26, active || hov);
         if (active) {
            graphics.fill(leftX + 1, cy + 1, leftX + 4, cy + 25, 0xFFD99A26);
         }
         Item dimIcon = resolveItem(CHART_DIM_ICONS[i]);
         if (dimIcon != null) {
            drawItem(graphics, new ItemStack(dimIcon), leftX + 8, cy + 5);
         }
         drawText(graphics, Component.literal(CHART_DIM_LABELS[i]), leftX + 30, cy + 9, active ? INK_LINK_HOVER : INK_TITLE);
         clickBoxes.add(new HitBox(leftX, cy, pageW, 26, () -> {
            chartIndex = idx;
            playPageSound();
         }));
      }

      List<String> tipLines = wrapPlainText(Component.translatable("compendium.ui.chart_fullscreen_hint").getString(), pageW - 4);
      int ty = pageBottom - tipLines.size() * (this.font.lineHeight + 2) - 2;
      for (String tl : tipLines) {
         drawText(graphics, Component.literal(tl), leftX + 2, ty, INK_MUTED);
         ty += this.font.lineHeight + 2;
      }

      CompendiumData.ChartEntry chart = page.charts.get(chartIndex);
      Identifier imgId = Identifier.tryParse(chart.imageId());
      int maxW = pageW - 4;
      int maxH = Math.max(60, pageBottom - pageTop - 16);
      int cw = maxW;
      int ch = Math.max(1, chart.height() * cw / Math.max(1, chart.width()));
      if (ch > maxH) {
         ch = maxH;
         cw = Math.max(1, chart.width() * ch / Math.max(1, chart.height()));
      }
      int cx = rightX + (pageW - cw) / 2;
      int cy = pageTop + 4 + (maxH - ch) / 2;
      boolean cHov = mouseX >= cx - 2 && mouseX < cx + cw + 2 && mouseY >= cy - 2 && mouseY < cy + ch + 2;
      drawArtworkFrame(graphics, cx, cy, cw, ch);
      if (imgId != null) {
         blitTex(graphics, imgId, cx, cy, 0, 0, cw, ch, cw, ch);
      }
      if (cHov) hoveredUiTooltip = Component.translatable("compendium.ui.click_fullscreen").getString();
      clickBoxes.add(new HitBox(cx - 2, cy - 2, cw + 4, ch + 4, () -> {
         chartFullscreen = true;
         playClickSound();
      }));
   }

   private void renderIllustrationFullscreen(GuiGraphicsExtractor graphics, String illusPath, int mouseX, int mouseY) {
      graphics.fill(0, 0, this.width, this.height, 0xEA0B0D14);
      IllusSpec spec = illustrationSpec(illusPath);
      Identifier illusId = Identifier.fromNamespaceAndPath("useful_ores", illusPath);

      int closeW = 72;
      int closeX = this.width - closeW - 14;
      boolean closeHov = mouseX >= closeX && mouseX < closeX + closeW && mouseY >= 8 && mouseY < 28;
      graphics.fill(closeX, 8, closeX + closeW, 28, closeHov ? 0xFFD94A40 : 0xFF6B2824);
      graphics.fill(closeX + 1, 9, closeX + closeW - 1, 27, closeHov ? 0xFF5A1E1A : 0xFF2A1412);
      drawText(graphics, Component.translatable("compendium.ui.close"), closeX + (closeW - this.font.width("Close")) / 2, 14, 0xFFF5E6D0);
      clickBoxes.add(new HitBox(closeX, 8, closeW, 20, () -> {
         fullscreenIllustration = null;
         playClickSound();
      }));

      drawText(graphics, Component.literal(spec.title()), (this.width - this.font.width(spec.title())) / 2, 14, 0xFFF5D878);

      int availW = Math.max(120, this.width - 36);
      int availH = Math.max(90, this.height - 76);
      int cw = availW;
      int ch = 448 * cw / 608;
      if (ch > availH) {
         ch = availH;
         cw = 608 * ch / 448;
      }
      int cx = (this.width - cw) / 2;
      int cy = 34 + (availH - ch) / 2;
      drawArtworkFrame(graphics, cx, cy, cw, ch);

      int frames = spec.cols() * spec.rows();
      if (frames > 1 && spec.frameMs() > 0) {
         int frame = (int) ((System.currentTimeMillis() / spec.frameMs()) % frames);
         int col = frame % spec.cols();
         int row = frame / spec.cols();
         blitTex(graphics, illusId, cx, cy, col * cw, row * ch, cw, ch, cw * spec.cols(), ch * spec.rows());
      } else {
         blitTex(graphics, illusId, cx, cy, 0, 0, cw, ch, cw, ch);
      }

      String caption = spec.cap1() + (spec.cap2().isEmpty() ? "" : "  |  " + spec.cap2());
      drawText(graphics, Component.literal(caption), (this.width - this.font.width(caption)) / 2, this.height - 26, 0xFFE8DCC0);
      String hint = "Click anywhere or press Esc to close";
      drawText(graphics, Component.literal(hint), (this.width - this.font.width(hint)) / 2, this.height - 13, 0xFF9C9078);
   }

   private void renderChartFullscreen(GuiGraphicsExtractor graphics, CompendiumData.Page page, int mouseX, int mouseY) {
      graphics.fill(0, 0, this.width, this.height, 0xEA0B0D14);
      chartIndex = Math.max(0, Math.min(chartIndex, page.charts.size() - 1));

      int btnW = 86;
      int gap = 6;
      int totalW = (page.charts.size() + 1) * btnW + page.charts.size() * gap;
      int bx0 = Math.max(8, (this.width - totalW) / 2);
      for (int i = 0; i < page.charts.size() && i < CHART_DIM_LABELS.length; i++) {
         int idx = i;
         int bx = bx0 + i * (btnW + gap);
         boolean active = (i == chartIndex);
         boolean hov = mouseX >= bx && mouseX < bx + btnW && mouseY >= 8 && mouseY < 28;
         graphics.fill(bx, 8, bx + btnW, 28, active ? 0xFFD99A26 : (hov ? 0xFF6B532B : 0xFF2B2218));
         graphics.fill(bx + 1, 9, bx + btnW - 1, 27, active ? 0xFF4A3114 : (hov ? 0xFF3A2A16 : 0xFF1A1510));
         String lbl = CHART_DIM_LABELS[i];
         drawText(graphics, Component.literal(lbl), bx + (btnW - this.font.width(lbl)) / 2, 14, active ? 0xFFF5D878 : 0xFFE0D0B0);
         clickBoxes.add(new HitBox(bx, 8, btnW, 20, () -> {
            chartIndex = idx;
            playClickSound();
         }));
      }
      int closeX = bx0 + page.charts.size() * (btnW + gap);
      boolean closeHov = mouseX >= closeX && mouseX < closeX + btnW && mouseY >= 8 && mouseY < 28;
      graphics.fill(closeX, 8, closeX + btnW, 28, closeHov ? 0xFFD94A40 : 0xFF6B2824);
      graphics.fill(closeX + 1, 9, closeX + btnW - 1, 27, closeHov ? 0xFF5A1E1A : 0xFF2A1412);
      drawText(graphics, Component.translatable("compendium.ui.close"), closeX + (btnW - this.font.width("Close")) / 2, 14, 0xFFF5E6D0);
      clickBoxes.add(new HitBox(closeX, 8, btnW, 20, () -> {
         chartFullscreen = false;
      fullscreenIllustration = null;
         playClickSound();
      }));

      CompendiumData.ChartEntry chart = page.charts.get(chartIndex);
      Identifier imgId = Identifier.tryParse(chart.imageId());
      int availW = Math.max(80, this.width - 24);
      int availH = Math.max(60, this.height - 54);
      int cw = availW;
      int ch = Math.max(1, chart.height() * cw / Math.max(1, chart.width()));
      if (ch > availH) {
         ch = availH;
         cw = Math.max(1, chart.width() * ch / Math.max(1, chart.height()));
      }
      int cx = (this.width - cw) / 2;
      int cy = 34 + (availH - ch) / 2;
      drawArtworkFrame(graphics, cx, cy, cw, ch);
      if (imgId != null) {
         blitTex(graphics, imgId, cx, cy, 0, 0, cw, ch, cw, ch);
      }
      String hint = "Click outside or press ESC to return to book";
      drawText(graphics, Component.literal(hint), (this.width - this.font.width(hint)) / 2, this.height - 13, 0xFFC0B498);
   }

   private void renderSpreadNavigation(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int totalSp = totalSpreads();
      int arrowY = footerY - 3;
      if (spreadIndex > 0) {
         int px = leftX;
         boolean hov = mouseX >= px - 2 && mouseX < px + 26 && mouseY >= arrowY - 1 && mouseY < arrowY + 15;
         blitWidget(graphics, px - (hov ? 2 : 0), arrowY, hov ? 72 : 48, 0, 24, 14);
         if (hov) hoveredUiTooltip = Component.translatable("compendium.button.previous").getString();
         clickBoxes.add(new HitBox(px - 2, arrowY - 1, 28, 16, this::prevSpread));
      }
      if (spreadIndex < totalSp - 1) {
         int nx = rightX + pageW - 24;
         boolean hov = mouseX >= nx - 2 && mouseX < nx + 26 && mouseY >= arrowY - 1 && mouseY < arrowY + 15;
         blitWidget(graphics, nx + (hov ? 2 : 0), arrowY, hov ? 24 : 0, 0, 24, 14);
         if (hov) hoveredUiTooltip = Component.translatable("compendium.button.next").getString();
         clickBoxes.add(new HitBox(nx - 2, arrowY - 1, 28, 16, this::nextSpread));
      }

      int leftNum = spreadIndex * 2 + 1;
      int rightNum = leftNum + 1;
      String lStr = "- " + leftNum + " -";
      String rStr = "- " + rightNum + " -";
      drawText(graphics, Component.literal(lStr), leftX + (pageW - this.font.width(lStr)) / 2, footerY, INK_MUTED);
      drawText(graphics, Component.literal(rStr), rightX + (pageW - this.font.width(rStr)) / 2, footerY, INK_MUTED);
   }

   private void renderPageFlipSweep(GuiGraphicsExtractor graphics) {
      if (flipDirection == 0) return;
      long elapsed = System.currentTimeMillis() - flipTimeMs;
      if (elapsed >= 170L) {
         flipDirection = 0;
         return;
      }
      float t = elapsed / 170.0f;
      int innerLeft = bookX + 14;
      int innerRight = bookX + bookW - 14;
      int span = innerRight - innerLeft;
      int sweepX = flipDirection > 0
         ? innerRight - (int) (span * t)
         : innerLeft + (int) (span * t);
      int bandW = 28;
      int alpha = (int) ((1.0f - Math.abs(t - 0.5f) * 2.0f) * 72.0f);
      int col = (Math.max(0, Math.min(255, alpha)) << 24) | 0x3D2612;
      int x0 = Math.max(innerLeft, sweepX - bandW / 2);
      int x1 = Math.min(innerRight, sweepX + bandW / 2);
      if (x1 > x0) {
         graphics.fill(x0, bookY + 12, x1, bookY + bookH - 16, col);
      }
   }

   private void drawParchmentCard(GuiGraphicsExtractor graphics, int x, int y, int w, int h, boolean hovered) {
      int bg = hovered ? CARD_HOVER_BG : CARD_BG;
      int bd = hovered ? CARD_HOVER_BORDER : CARD_BORDER;
      graphics.fill(x, y, x + w, y + h, bg);
      graphics.fill(x, y, x + w, y + 1, bd);
      graphics.fill(x, y + h - 1, x + w, y + h, bd);
      graphics.fill(x, y, x + 1, y + h, bd);
      graphics.fill(x + w - 1, y, x + w, y + h, bd);
   }

   private void drawArtworkFrame(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
      graphics.fill(x - 2, y - 2, x + w + 2, y + h + 2, FRAME_DARK);
      graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, FRAME_GOLD);
   }

   private void drawFramedBanner(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
      drawArtworkFrame(graphics, x, y, w, h);
      blitTex(graphics, BANNER_TEXTURE, x, y, 0, 0, w, h, w, h);
   }

   private void drawDivider(GuiGraphicsExtractor graphics, int x, int y, int width) {
      int dw = Math.min(160, width);
      int dx = x + (width - dw) / 2;
      int uOff = (160 - dw) / 2;
      blitWidget(graphics, dx, y, uOff, 68, dw, 7);
   }

   private void renderBookTooltip(GuiGraphicsExtractor graphics, String text, int mouseX, int mouseY) {
      int tw = this.font.width(text);
      int boxW = tw + 10;
      int boxH = this.font.lineHeight + 7;
      int tx = mouseX + 10;
      int ty = mouseY - 14;
      if (tx + boxW > this.width - 4) tx = mouseX - boxW - 6;
      if (ty < 4) ty = mouseY + 12;
      graphics.fill(tx - 1, ty - 1, tx + boxW + 1, ty + boxH + 1, 0xF024130A);
      graphics.fill(tx, ty, tx + boxW, ty + boxH, 0xF0382012);
      graphics.fill(tx, ty, tx + boxW, ty + 1, 0xFFD9A844);
      graphics.fill(tx, ty + boxH - 1, tx + boxW, ty + boxH, 0xFF8C621C);
      graphics.fill(tx, ty, tx + 1, ty + boxH, 0xFFD9A844);
      graphics.fill(tx + boxW - 1, ty, tx + boxW, ty + boxH, 0xFF8C621C);
      drawText(graphics, Component.literal(text), tx + 5, ty + 4, 0xFFF7E9C8);
   }

   private static int darken(int argb, float factor) {
      int a = (argb >>> 24) & 0xFF;
      int r = (int) (((argb >>> 16) & 0xFF) * factor);
      int g = (int) (((argb >>> 8) & 0xFF) * factor);
      int b = (int) ((argb & 0xFF) * factor);
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   private static int lighten(int argb, float amount) {
      int a = (argb >>> 24) & 0xFF;
      int r = Math.min(255, (int) (((argb >>> 16) & 0xFF) + 255 * amount));
      int g = Math.min(255, (int) (((argb >>> 8) & 0xFF) + 255 * amount));
      int b = Math.min(255, (int) ((argb & 0xFF) + 255 * amount));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   private static Item resolveItem(String itemId) {
      if (itemId == null || itemId.isEmpty()) return null;
      Identifier id = Identifier.tryParse(itemId);
      return id != null ? BuiltInRegistries.ITEM.getValue(id) : null;
   }

   private static Item resolveIconWithFallback(String primaryId, String fallbackId) {
      Item item = resolveItem(primaryId);
      if (item != null && item != Items.AIR) return item;
      return resolveItem(fallbackId);
   }

   private String labelForItem(String id) {
      Item item = resolveItem(id);
      return item != null ? Component.translatable(item.getDescriptionId()).getString() : (id != null ? id : "");
   }

   private static int nonNullBottleCount(String[] bottles) {
      if (bottles == null) return 0;
      int count = 0;
      for (String b : bottles) {
         if (b != null) count++;
      }
      return count;
   }

   private VialCycleFrame vialCycleFor(CompendiumData.Recipe recipe) {
      if (recipe.type != CompendiumData.Recipe.Type.BREWING || recipe.outputItemId == null) return null;

      boolean isFuse = recipe.outputItemId.equals("useful_ores:sperrylite_catalytic_vial")
         && nonNullBottleCount(recipe.brewingBottles) == 3;
      boolean isSplash = recipe.outputItemId.equals("useful_ores:sperrylite_catalytic_vial_splash");
      boolean isLingering = recipe.outputItemId.equals("useful_ores:sperrylite_catalytic_vial_lingering");
      if (!isFuse && !isSplash && !isLingering) return null;

      int idx = (int) ((System.currentTimeMillis() / BREW_CYCLE_MS) % VIAL_EXAMPLE_PAIRS.size());
      PotionPair pair = VIAL_EXAMPLE_PAIRS.get(idx);

      if (isFuse) {
         Item vial = resolveItem("useful_ores:sperrylite_catalytic_vial");
         if (vial == null) return null;
         List<ItemStack> bottles = List.of(
            examplePotionStack(pair.a()),
            new ItemStack(vial),
            examplePotionStack(pair.b())
         );
         return new VialCycleFrame(bottles, exampleMergedVialStack(vial, pair));
      }
      if (isSplash) {
         Item vial = resolveItem("useful_ores:sperrylite_catalytic_vial");
         Item splash = resolveItem("useful_ores:sperrylite_catalytic_vial_splash");
         if (vial == null || splash == null) return null;
         return new VialCycleFrame(List.of(exampleMergedVialStack(vial, pair)), exampleMergedVialStack(splash, pair));
      }
      Item splash = resolveItem("useful_ores:sperrylite_catalytic_vial_splash");
      Item lingering = resolveItem("useful_ores:sperrylite_catalytic_vial_lingering");
      if (splash == null || lingering == null) return null;
      return new VialCycleFrame(List.of(exampleMergedVialStack(splash, pair)), exampleMergedVialStack(lingering, pair));
   }

   @Override
   public void onClose() {
      if (chartFullscreen || fullscreenIllustration != null) {
         chartFullscreen = false;
         fullscreenIllustration = null;
         playClickSound();
         return;
      }
      super.onClose();
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (handleBookClick(event.x(), event.y())) return true;
      return super.mouseClicked(event, doubleClick);
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      if (handleBookScroll(scrollY)) return true;
      return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
   }

   private boolean handleBookClick(double mouseX, double mouseY) {
      for (int i = clickBoxes.size() - 1; i >= 0; i--) {
         HitBox box = clickBoxes.get(i);
         if (box.contains(mouseX, mouseY)) {
            box.action().run();
            return true;
         }
      }
      if (chartFullscreen || fullscreenIllustration != null) {
         chartFullscreen = false;
         fullscreenIllustration = null;
         playClickSound();
         return true;
      }
      return false;
   }

   private boolean handleBookScroll(double scrollY) {
      if (chartFullscreen || fullscreenIllustration != null) return false;
      if (scrollY < 0) {
         nextSpread();
         return true;
      }
      if (scrollY > 0) {
         prevSpread();
         return true;
      }
      return false;
   }

   private void blitTex(GuiGraphicsExtractor graphics, Identifier tex, int x, int y, float u, float v, int w, int h, int tw, int th) {
      graphics.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, u, v, w, h, tw, th);
   }

   private void blitWidget(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int w, int h) {
      graphics.blit(RenderPipelines.GUI_TEXTURED, BOOK_WIDGETS_TEXTURE, x, y, (float) u, (float) v, w, h, WIDGETS_TEX_W, WIDGETS_TEX_H);
   }

   private void drawText(GuiGraphicsExtractor graphics, Component comp, int x, int y, int color) {
      graphics.text(this.font, comp, x, y, color, false);
   }

   private void drawFittedText(GuiGraphicsExtractor graphics, Component comp, int x, int y, int maxWidth, int color) {
      int w = this.font.width(comp);
      if (w <= maxWidth || maxWidth <= 0) {
         drawText(graphics, comp, x, y, color);
         return;
      }
      float scale = Math.max(0.62F, (float) maxWidth / (float) w);
      float yOff = y + (this.font.lineHeight * (1.0F - scale)) * 0.5F;
      graphics.pose().pushMatrix();
      graphics.pose().translate((float) x, yOff);
      graphics.pose().scale(scale, scale);
      graphics.text(this.font, comp, 0, 0, color, false);
      graphics.pose().popMatrix();
   }

   private void drawItem(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
      graphics.item(stack, x, y);
   }

   private void drawItemDecorations(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
      graphics.itemDecorations(this.font, stack, x, y);
   }

   private void renderItemTooltip(GuiGraphicsExtractor graphics, ItemStack stack, int mouseX, int mouseY) {
      graphics.setTooltipForNextFrame(this.font, stack, mouseX, mouseY);
   }
   @SuppressWarnings("unchecked")
   private static void applyRotatingPotion(ItemStack stack) {
      net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion>[] list = new net.minecraft.core.Holder[]{
         net.minecraft.world.item.alchemy.Potions.HEALING,
         net.minecraft.world.item.alchemy.Potions.SWIFTNESS,
         net.minecraft.world.item.alchemy.Potions.STRENGTH,
         net.minecraft.world.item.alchemy.Potions.REGENERATION,
         net.minecraft.world.item.alchemy.Potions.FIRE_RESISTANCE,
         net.minecraft.world.item.alchemy.Potions.POISON,
         net.minecraft.world.item.alchemy.Potions.NIGHT_VISION,
         net.minecraft.world.item.alchemy.Potions.LEAPING
      };
      int idx = (int) ((System.currentTimeMillis() / 1300L) % list.length);
      stack.set(net.minecraft.core.component.DataComponents.POTION_CONTENTS, new net.minecraft.world.item.alchemy.PotionContents(list[idx]));
   }

   private static Component localizedPageTitle(String title) {
      return Component.literal(localizedPageTitleText(title));
   }

   private static String localizedMaterialTitleName(String material, String base) {
      return switch (base) {
         case "es" -> switch (material.toLowerCase()) { case "arcanite" -> "arcanita"; case "argentite" -> "argentita"; case "chromite" -> "cromita"; case "enderium" -> "enderium"; case "fulgurite" -> "fulgurita"; case "ilmenite" -> "ilmenita"; case "lonsdaleite" -> "lonsdaleíta"; case "nyxium" -> "nyxium"; case "osmium" -> "osmio"; case "painite" -> "painita"; case "phosgene" -> "fosgeno"; case "scheelite" -> "scheelita"; case "solarite" -> "solarita"; case "sperrylite" -> "sperrylita"; case "subspace" -> "subespacio"; case "voidshard" -> "esquirla del vacío"; case "zephyrite" -> "zefirita"; default -> material; };
         case "pt" -> switch (material.toLowerCase()) { case "arcanite" -> "arcanita"; case "argentite" -> "argentita"; case "chromite" -> "cromita"; case "enderium" -> "enderium"; case "fulgurite" -> "fulgurita"; case "ilmenite" -> "ilmenita"; case "lonsdaleite" -> "lonsdaleíta"; case "nyxium" -> "nyxium"; case "osmium" -> "ósmio"; case "painite" -> "painita"; case "phosgene" -> "fosgênio"; case "scheelite" -> "scheelita"; case "solarite" -> "solarita"; case "sperrylite" -> "sperrylita"; case "subspace" -> "subespaço"; case "voidshard" -> "estilhaço do vazio"; case "zephyrite" -> "zefirita"; default -> material; };
         case "fr" -> switch (material.toLowerCase()) { case "arcanite" -> "arcanite"; case "argentite" -> "argentite"; case "chromite" -> "chromite"; case "enderium" -> "enderium"; case "fulgurite" -> "fulgurite"; case "ilmenite" -> "ilménite"; case "lonsdaleite" -> "lonsdaléite"; case "nyxium" -> "nyxium"; case "osmium" -> "osmium"; case "painite" -> "painite"; case "phosgene" -> "phosgène"; case "scheelite" -> "scheelite"; case "solarite" -> "solarite"; case "sperrylite" -> "sperrylite"; case "subspace" -> "sous-espace"; case "voidshard" -> "éclat du vide"; case "zephyrite" -> "zéphyrite"; default -> material; };
         case "it" -> switch (material.toLowerCase()) { case "arcanite" -> "arcanite"; case "argentite" -> "argentite"; case "chromite" -> "cromite"; case "enderium" -> "enderium"; case "fulgurite" -> "fulgurite"; case "ilmenite" -> "ilmenite"; case "lonsdaleite" -> "lonsdaleite"; case "nyxium" -> "nyxium"; case "osmium" -> "osmio"; case "painite" -> "painite"; case "phosgene" -> "fosgene"; case "scheelite" -> "scheelite"; case "solarite" -> "solarite"; case "sperrylite" -> "sperrylite"; case "subspace" -> "sottospazio"; case "voidshard" -> "scheggia del vuoto"; case "zephyrite" -> "zefirite"; default -> material; };
         case "ru" -> switch (material.toLowerCase()) { case "arcanite" -> "арканит"; case "argentite" -> "аргентит"; case "chromite" -> "хромит"; case "enderium" -> "эндериум"; case "fulgurite" -> "фульгурит"; case "ilmenite" -> "ильменит"; case "lonsdaleite" -> "лонсдейлит"; case "nyxium" -> "никсиум"; case "osmium" -> "осмий"; case "painite" -> "пейнит"; case "phosgene" -> "фосген"; case "scheelite" -> "шеелит"; case "solarite" -> "солярит"; case "sperrylite" -> "сперрилит"; case "subspace" -> "подпространство"; case "voidshard" -> "осколок пустоты"; case "zephyrite" -> "зефирит"; default -> material; };
         case "zh" -> switch (material.toLowerCase()) { case "arcanite" -> "奥术石"; case "argentite" -> "辉银矿"; case "chromite" -> "铬铁矿"; case "enderium" -> "末影素"; case "fulgurite" -> "雷击石"; case "ilmenite" -> "钛铁矿"; case "lonsdaleite" -> "六方金刚石"; case "nyxium" -> "暗夜素"; case "osmium" -> "锇"; case "painite" -> "红硼钙铝石"; case "phosgene" -> "光气"; case "scheelite" -> "白钨矿"; case "solarite" -> "日耀石"; case "sperrylite" -> "砷铂矿"; case "subspace" -> "亚空间"; case "voidshard" -> "虚空碎片"; case "zephyrite" -> "和风石"; default -> material; };
         default -> material;
      };
   }

   private static String localizedPageTitleText(String title) {
      String lang = Minecraft.getInstance().getLanguageManager().getSelected().toLowerCase();
      String base = lang.contains("_") ? lang.substring(0, lang.indexOf('_')) : lang;
      if (title.equals("Ore Generation")) return switch (base) {
         case "es" -> "Generación de minerales"; case "pt" -> "Geração de minérios";
         case "fr" -> "Génération des minerais"; case "it" -> "Generazione dei minerali";
         case "ru" -> "Генерация руд"; case "zh" -> "矿物生成"; default -> title;
      };
      if (title.equals("Special Arrows")) return switch (base) {
         case "es" -> "Flechas especiales"; case "pt" -> "Flechas especiais";
         case "fr" -> "Flèches spéciales"; case "it" -> "Frecce speciali";
         case "ru" -> "Особые стрелы"; case "zh" -> "特殊箭矢"; default -> title;
      };
      if (title.equals("Pickaxe Tier List")) return switch (base) {
         case "es" -> "Niveles de pico"; case "pt" -> "Níveis de picareta";
         case "fr" -> "Niveaux de pioche"; case "it" -> "Livelli dei picconi";
         case "ru" -> "Уровни кирок"; case "zh" -> "镐的等级"; default -> title;
      };
      if (title.equals("Attributed Subspace Gear")) return switch (base) {
         case "es" -> "Equipo de subespacio atribuido"; case "pt" -> "Equipamento de subspace atribuído";
         case "fr" -> "Équipement de subspace attribué"; case "it" -> "Equipaggiamento subspace attribuito";
         case "ru" -> "Атрибутированное снаряжение сабспейса"; case "zh" -> "附效次元装备"; default -> title;
      };
      if (title.equals("Painite Fury")) return switch (base) {
         case "es" -> "Furia de painita"; case "pt" -> "Fúria da painite";
         case "fr" -> "Furie de painite"; case "it" -> "Furia della painite";
         case "ru" -> "Ярость пайнита"; case "zh" -> "痛石狂怒"; default -> title;
      };
      if (title.equals("Chromite Piston")) return switch (base) {
         case "es" -> "Pistón de cromita"; case "pt" -> "Pistão de cromita"; case "fr" -> "Piston en chromite";
         case "it" -> "Pistone in cromite"; case "ru" -> "Поршень из хромита"; case "zh" -> "铬铁矿活塞"; default -> title;
      };
      if (title.equals("Wireless Redstone Relay")) return switch (base) {
         case "es" -> "Relé de redstone inalámbrico"; case "pt" -> "Relé de redstone sem fio"; case "fr" -> "Relais de redstone sans fil";
         case "it" -> "Relè di redstone senza fili"; case "ru" -> "Беспроводное реле редстоуна"; case "zh" -> "无线红石继电器"; default -> title;
      };
      if (title.equals("Redstone Clock")) return switch (base) {
         case "es" -> "Reloj de redstone"; case "pt" -> "Relógio de redstone"; case "fr" -> "Horloge de redstone";
         case "it" -> "Orologio di redstone"; case "ru" -> "Часы редстоуна"; case "zh" -> "红石时钟"; default -> title;
      };
      if (title.equals("AND Gate")) return switch (base) {
         case "es" -> "Puerta AND"; case "pt" -> "Porta AND"; case "fr" -> "Porte ET"; case "it" -> "Porta AND";
         case "ru" -> "Элемент И"; case "zh" -> "与门"; default -> title;
      };
      if (title.equals("NAND Gate")) return switch (base) {
         case "es" -> "Puerta NAND"; case "pt" -> "Porta NAND"; case "fr" -> "Porte NON-ET"; case "it" -> "Porta NAND";
         case "ru" -> "Элемент И-НЕ"; case "zh" -> "与非门"; default -> title;
      };
      if (title.equals("OR Gate")) return switch (base) {
         case "es" -> "Puerta OR"; case "pt" -> "Porta OR"; case "fr" -> "Porte OU"; case "it" -> "Porta OR";
         case "ru" -> "Элемент ИЛИ"; case "zh" -> "或门"; default -> title;
      };
      if (title.equals("NOR Gate")) return switch (base) {
         case "es" -> "Puerta NOR"; case "pt" -> "Porta NOR"; case "fr" -> "Porte NON-OU"; case "it" -> "Porta NOR";
         case "ru" -> "Элемент ИЛИ-НЕ"; case "zh" -> "或非门"; default -> title;
      };
      if (title.equals("XOR Gate")) return switch (base) {
         case "es" -> "Puerta XOR"; case "pt" -> "Porta XOR"; case "fr" -> "Porte OU exclusif"; case "it" -> "Porta XOR";
         case "ru" -> "Элемент исключающее ИЛИ"; case "zh" -> "异或门"; default -> title;
      };
      if (title.equals("NOT Gate")) return switch (base) {
         case "es" -> "Puerta NOT"; case "pt" -> "Porta NOT"; case "fr" -> "Inverseur"; case "it" -> "Porta NOT";
         case "ru" -> "Инвертор НЕ"; case "zh" -> "非门"; default -> title;
      };
      if (title.equals("Argentite Filter")) return switch (base) {
         case "es" -> "Filtro de argentita"; case "pt" -> "Filtro de argentita"; case "fr" -> "Filtre en argentite";
         case "it" -> "Filtro in argentite"; case "ru" -> "Фильтр из аргентита"; case "zh" -> "辉银矿过滤器"; default -> title;
      };
      if (title.equals("Fulgurite Electric Trap")) return switch (base) {
         case "es" -> "Trampa eléctrica de fulgurita"; case "pt" -> "Armadilha elétrica de fulgurita"; case "fr" -> "Piège électrique en fulgurite";
         case "it" -> "Trappola elettrica in fulgurite"; case "ru" -> "Электрическая ловушка из фульгурита"; case "zh" -> "闪电石电击陷阱"; default -> title;
      };
      if (title.equals("Catalytic Vial")) return switch (base) {
         case "es" -> "Vial catalítico"; case "pt" -> "Frasco catalítico"; case "fr" -> "Fiole catalytique";
         case "it" -> "Fiala catalitica"; case "ru" -> "Каталитический сосуд"; case "zh" -> "催化药剂瓶"; default -> title;
      };
      if (title.equals("Arcanite XP Jar")) return switch (base) {
         case "es" -> "Frasco de experiencia de arcanita"; case "pt" -> "Jarro de XP de arcanita"; case "fr" -> "Bocal d’XP en arcanite";
         case "it" -> "Barattolo XP di arcanite"; case "ru" -> "Банка опыта из арканита"; case "zh" -> "奥术矿经验罐"; default -> title;
      };
      if (title.equals("Nyxiumnite Staff")) return switch (base) {
         case "es" -> "Bastón de nyxiumnita"; case "pt" -> "Cajado de nyxiumnita"; case "fr" -> "Bâton de nyxiumnite";
         case "it" -> "Bastone di nyxiumnite"; case "ru" -> "Посох никсиумнита"; case "zh" -> "次元镍晶法杖"; default -> title;
      };
      if (title.equals("Meteor Staff")) return switch (base) {
         case "es" -> "Bastón de meteorito"; case "pt" -> "Cajado de meteorito"; case "fr" -> "Bâton météorique";
         case "it" -> "Bastone meteorico"; case "ru" -> "Метеоритный посох"; case "zh" -> "陨石法杖"; default -> title;
      };
      if (title.equals("Nyxium-Arcanite Core")) return switch (base) {
         case "es" -> "Núcleo de nyxium y arcanita"; case "pt" -> "Núcleo de Nyxium-Arcanita"; case "fr" -> "Noyau nyxium-arcanite";
         case "it" -> "Nucleo Nyxium-Arcanite"; case "ru" -> "Ядро никсиум-арканит"; case "zh" -> "次元镍晶奥术核心"; default -> title;
      };
      if (title.equals("Volatile Nyxiumnite Core")) return switch (base) {
         case "es" -> "Núcleo de nyxiumnita volátil"; case "pt" -> "Núcleo de nyxiumnita volátil"; case "fr" -> "Noyau de nyxiumnite volatile";
         case "it" -> "Nucleo di nyxiumnite volatile"; case "ru" -> "Нестабильное ядро никсиумнита"; case "zh" -> "不稳定次元镍晶核心"; default -> title;
      };
      if (title.equals("Meteorite Core Shard")) return switch (base) {
         case "es" -> "Fragmento del núcleo de meteorito"; case "pt" -> "Fragmento do núcleo de meteorito"; case "fr" -> "Éclat de noyau de météorite";
         case "it" -> "Scheggia del nucleo di meteorite"; case "ru" -> "Осколок ядра метеорита"; case "zh" -> "陨石核心碎片"; default -> title;
      };
      if (title.equals("Volatile Meteorite Core")) return switch (base) {
         case "es" -> "Núcleo de meteorito volátil"; case "pt" -> "Núcleo de meteorito volátil"; case "fr" -> "Noyau de météorite volatile";
         case "it" -> "Nucleo di meteorite volatile"; case "ru" -> "Нестабильное ядро метеорита"; case "zh" -> "不稳定陨石核心"; default -> title;
      };
      if (title.equals("Silver Core Arcanite Shard")) return switch (base) {
         case "es" -> "Fragmento de arcanita con núcleo de plata"; case "pt" -> "Fragmento de arcanita com núcleo de prata"; case "fr" -> "Éclat d’arcanite à noyau d’argent";
         case "it" -> "Scheggia di arcanite con nucleo d’argento"; case "ru" -> "Осколок арканита с серебряным ядром"; case "zh" -> "银芯奥术碎片"; default -> title;
      };
      if (title.equals("Dark Core")) return switch (base) {
         case "es" -> "Núcleo oscuro"; case "pt" -> "Núcleo sombrio"; case "fr" -> "Noyau sombre";
         case "it" -> "Nucleo oscuro"; case "ru" -> "Тёмное ядро"; case "zh" -> "暗影核心"; default -> title;
      };
      if (title.endsWith(" Armor Set")) {
         String material = title.substring(0, title.length() - " Armor Set".length());
         String translated = localizedMaterialTitleName(material, base);
         return switch (base) {
            case "es" -> "Armadura de " + translated;
            case "pt" -> "Conjunto de armadura de " + translated;
            case "fr" -> "Armure en " + translated;
            case "it" -> "Armatura di " + translated;
            case "ru" -> "Комплект брони: " + translated;
            case "zh" -> translated + "盔甲套装";
            default -> title;
         };
      }
      if (title.endsWith(" Weapons & Tools")) {
         String material = title.substring(0, title.length() - " Weapons & Tools".length());
         String translated = localizedMaterialTitleName(material, base);
         return switch (base) {
            case "es" -> "Armas y herramientas de " + translated;
            case "pt" -> "Armas e ferramentas de " + translated;
            case "fr" -> "Armes et outils en " + translated;
            case "it" -> "Armi e strumenti di " + translated;
            case "ru" -> "Оружие и инструменты: " + translated;
            case "zh" -> translated + "武器与工具";
            default -> title;
         };
      }
      if (title.equals("Farseeker Crystal")) return switch (base) { case "es" -> "Cristal buscador"; case "pt" -> "Cristal Farseeker"; case "fr" -> "Cristal Farseeker"; case "it" -> "Cristallo Farseeker"; case "ru" -> "Кристалл искателя"; case "zh" -> "寻迹水晶"; default -> title; };
      if (title.equals("Extruding Crystal Ore")) return switch (base) { case "es" -> "Mineral de cristal extrusor"; case "pt" -> "Minério de Cristal Extrusor"; case "fr" -> "Minerai de cristal extrudé"; case "it" -> "Minerale di cristallo estruso"; case "ru" -> "Руда экструдированного кристалла"; case "zh" -> "挤出水晶矿石"; default -> title; };
      if (title.equals("Extruding Crystal Nugget")) return switch (base) { case "es" -> "Pepita de cristal extrusor"; case "pt" -> "Pepita de Cristal Extrusor"; case "fr" -> "Pépite de cristal extrudé"; case "it" -> "Pepita di cristallo estruso"; case "ru" -> "Самородок экструдированного кристалла"; case "zh" -> "挤出水晶粒"; default -> title; };
      if (title.equals("Extruding Crystal")) return switch (base) { case "es" -> "Cristal extrusor"; case "pt" -> "Cristal Extrusor"; case "fr" -> "Cristal extrudé"; case "it" -> "Cristallo estruso"; case "ru" -> "Экструдированный кристалл"; case "zh" -> "挤出水晶"; default -> title; };
      if (title.equals("Extruding Nether Star")) return switch (base) { case "es" -> "Estrella del Nether extrusora"; case "pt" -> "Estrela do Nether Extrusora"; case "fr" -> "Étoile du Nether extrudée"; case "it" -> "Stella del Nether estrusa"; case "ru" -> "Экструдированная звезда Незера"; case "zh" -> "挤出下界之星"; default -> title; };
      if (title.equals("Heated Shard")) return switch (base) { case "es" -> "Fragmento calentado"; case "pt" -> "Fragmento Aquecido"; case "fr" -> "Éclat chauffé"; case "it" -> "Scheggia riscaldata"; case "ru" -> "Нагретый осколок"; case "zh" -> "热能碎片"; default -> title; };
      if (title.equals("Meteor Bomb")) return switch (base) { case "es" -> "Bomba de meteorito"; case "pt" -> "Bomba de Meteorito"; case "fr" -> "Bombe météoritique"; case "it" -> "Bomba meteorica"; case "ru" -> "Метеоритная бомба"; case "zh" -> "陨石炸弹"; default -> title; };
      if (title.equals("Phosgene Potion Powders")) return switch (base) { case "es" -> "Polvos de poción de fosgeno"; case "pt" -> "Pós de Poção de Fosgênio"; case "fr" -> "Poudres de potion au phosgène"; case "it" -> "Polveri per pozioni al fosgene"; case "ru" -> "Порошки фосгенового зелья"; case "zh" -> "光气药水粉末"; default -> title; };
      if (title.equals("Lonsdaleite Layer Glue")) return switch (base) { case "es" -> "Pegamento de capa de lonsdaleíta"; case "pt" -> "Cola de Camada de Lonsdaleíta"; case "fr" -> "Colle à couche de lonsdaléite"; case "it" -> "Colla per strato di lonsdaleite"; case "ru" -> "Клей для слоя лонсдейлита"; case "zh" -> "朗斯代尔石涂层胶"; default -> title; };
      if (title.equals("Ancient Pedestal")) return switch (base) { case "es" -> "Pedestal antiguo"; case "pt" -> "Pedestal Antigo"; case "fr" -> "Piédestal ancien"; case "it" -> "Piedistallo antico"; case "ru" -> "Древний пьедестал"; case "zh" -> "远古基座"; default -> title; };
      if (title.equals("Titanium Rail")) return switch (base) { case "es" -> "Raíl de titanio"; case "pt" -> "Trilho de Titânio"; case "fr" -> "Rail en titane"; case "it" -> "Binario in titanio"; case "ru" -> "Титановые рельсы"; case "zh" -> "钛铁轨"; default -> title; };
      if (title.equals("Titanium Controller Rail")) return switch (base) { case "es" -> "Raíl controlador de titanio"; case "pt" -> "Trilho Controlador de Titânio"; case "fr" -> "Rail contrôleur en titane"; case "it" -> "Binario controllore in titanio"; case "ru" -> "Титановые рельсы-переключатели"; case "zh" -> "钛控制铁轨"; default -> title; };
      if (title.equals("Enderium Rail")) return switch (base) { case "es" -> "Raíl de enderio"; case "pt" -> "Trilho de Enderium"; case "fr" -> "Rail en enderium"; case "it" -> "Binario di enderium"; case "ru" -> "Рельсы из эндериума"; case "zh" -> "末影铁轨"; default -> title; };
      if (title.equals("Solarite Rail")) return switch (base) { case "es" -> "Raíl de solarita"; case "pt" -> "Trilho de Solarite"; case "fr" -> "Rail en solarite"; case "it" -> "Binario di Solarite"; case "ru" -> "Рельсы Solarite"; case "zh" -> "日耀矿铁轨"; default -> title; };
      if (title.equals("Solarite Furnace")) return switch (base) { case "es" -> "Horno de solarita"; case "pt" -> "Fornalha de Solarite"; case "fr" -> "Fourneau de solarite"; case "it" -> "Fornace di Solarite"; case "ru" -> "Печь Solarite"; case "zh" -> "日耀矿熔炉"; default -> title; };
      if (title.equals("Solar Battery")) return switch (base) { case "es" -> "Batería solarita"; case "pt" -> "Bateria de Solarite"; case "fr" -> "Batterie de solarite"; case "it" -> "Batteria di Solarite"; case "ru" -> "Батарея Solarite"; case "zh" -> "日耀矿电池"; default -> title; };
      if (title.equals("Solarite Battery Minecart")) return switch (base) { case "es" -> "Vagoneta con batería de solarita"; case "pt" -> "Vagão com Bateria de Solarite"; case "fr" -> "Wagonnet à batterie de solarite"; case "it" -> "Carrello con batteria di Solarite"; case "ru" -> "Вагонетка с батареей Solarite"; case "zh" -> "日耀矿电池矿车"; default -> title; };
      if (title.equals("Super Beacon")) return switch (base) { case "es" -> "Superbaliza"; case "pt" -> "Super Sinalizador"; case "fr" -> "Super-balise"; case "it" -> "Super Faro"; case "ru" -> "Супер-маяк"; case "zh" -> "超级信标"; default -> title; };
      if (title.equals("Nyxium Dark Barrier")) return switch (base) { case "es" -> "Barrera oscura de nyxium"; case "pt" -> "Barreira Sombria de Nyxium"; case "fr" -> "Barrière sombre en Nyxium"; case "it" -> "Barriera oscura di Nyxium"; case "ru" -> "Тёмный барьер из Nyxium"; case "zh" -> "Nyxium 暗能屏障"; default -> title; };
      if (title.equals("Scheelite Chisel")) return switch (base) { case "es" -> "Cincel de scheelita"; case "pt" -> "Cinzel de Scheelita"; case "fr" -> "Ciseau en scheelite"; case "it" -> "Scalpello di scheelite"; case "ru" -> "Шеелитовый резец"; case "zh" -> "白钨矿凿子"; default -> title; };
      if (title.equals("Titanium Lock")) return switch (base) { case "es" -> "Cerradura de titanio"; case "pt" -> "Fechadura de Titânio"; case "fr" -> "Serrure en titane"; case "it" -> "Serratura in titanio"; case "ru" -> "Титановый замок"; case "zh" -> "钛锁"; default -> title; };
      if (title.equals("Titanium Key")) return switch (base) { case "es" -> "Llave de titanio"; case "pt" -> "Chave de Titânio"; case "fr" -> "Clé en titane"; case "it" -> "Chiave di titanio"; case "ru" -> "Титановый ключ"; case "zh" -> "钛钥匙"; default -> title; };
      if (title.equals("Crashed Meteorite")) return switch (base) { case "es" -> "Meteorito estrellado"; case "pt" -> "Meteorito Caído"; case "fr" -> "Météorite écrasée"; case "it" -> "Meteorite precipitato"; case "ru" -> "Упавший метеорит"; case "zh" -> "坠落陨石"; default -> title; };
      if (title.equals("Ancient Pedestal Chamber")) return switch (base) { case "es" -> "Cámara del pedestal antiguo"; case "pt" -> "Câmara do Pedestal Antigo"; case "fr" -> "Chambre du piédestal ancien"; case "it" -> "Camera del Piedistallo Antico"; case "ru" -> "Камера древнего пьедестала"; case "zh" -> "远古基座密室"; default -> title; };
      if (title.equals("Torches")) return switch (base) { case "es" -> "Antorchas"; case "pt" -> "Tochas"; case "fr" -> "Torches"; case "it" -> "Torce"; case "ru" -> "Факелы"; case "zh" -> "火把"; default -> title; };
      if (title.equals("Lanterns")) return switch (base) { case "es" -> "Faroles"; case "pt" -> "Lanternas"; case "fr" -> "Lanternes"; case "it" -> "Lanterne"; case "ru" -> "Фонари"; case "zh" -> "灯笼"; default -> title; };
      if (title.equals("Campfires")) return switch (base) { case "es" -> "Fogatas"; case "pt" -> "Fogueiras"; case "fr" -> "Feux de camp"; case "it" -> "Fuochi da campo"; case "ru" -> "Костры"; case "zh" -> "营火"; default -> title; };
      return title;
   }
}
