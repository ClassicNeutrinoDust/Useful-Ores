package com.neutrinodust.useful_ores.client;

import com.neutrinodust.useful_ores.compendium.CompendiumData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CompendiumScreen extends Screen {

   private static final Pattern LINK_PATTERN = Pattern.compile("\\[([^\\]]+)]\\(([^/]+)/([^)]+)\\)");

   private static final int PANEL_BG = 0xFFC6C6C6;
   private static final int PANEL_BEVEL_LIGHT = 0xFFFFFFFF;
   private static final int PANEL_BEVEL_DARK = 0xFF555555;
   private static final int PANEL_OUTER_BORDER = 0xFF000000;
   private static final int SLOT_BG = 0xFF8B8B8B;
   private static final int SLOT_HOVER_BG = 0xFFA6D0FF;
   private static final int SLOT_BEVEL_DARK = 0xFF373737;
   private static final int SLOT_BEVEL_LIGHT = 0xFFFFFFFF;
   private static final int TITLE_COLOR = 0xFF404040;
   private static final int BODY_COLOR = 0xFF404040;
   private static final int LINK_COLOR = 0xFF1E4FCC;
   private static final int LINK_HOVER_COLOR = 0xFF3D6EEF;
   private static final int TAB_TEXT_COLOR = 0xFF404040;
   private static final int LABEL_COLOR = 0xFF262626;
   private static final int LABEL_HOVER_COLOR = 0xFF1E4FCC;
   private static final int COUNTER_COLOR = 0xFF6B6B6B;

   private int chapterIndex = 0;
   private int pageIndex = 0;
   private int subPageIndex = 0;
   private int gridScroll = 0;

   private int panelX, panelY, panelW, panelH;
   private int tabW = 100;

   private final List<LinkHitbox> linkHitboxes = new ArrayList<>();

   private final List<GridHitbox> gridHitboxes = new ArrayList<>();

   private List<SubPage> subPages = List.of();

   private ItemStack hoveredRecipeStack = ItemStack.EMPTY;
   private int currentMouseX;
   private int currentMouseY;

   private Button backButton;
   private Button prevButton;
   private Button nextButton;
   private Button doneButton;
   private final List<Button> tabButtons = new ArrayList<>();
   private final List<Button> chartTabButtons = new ArrayList<>();
   private final List<Button> chartFullscreenButtons = new ArrayList<>();
   private Button chartFullscreenCloseButton;
   private int chartIndex = 0;
   private boolean chartFullscreen = false;
   private int chartBoxX, chartBoxY, chartBoxW, chartBoxH;

   private static final int GRID_CELL_W = 150;
   private static final int GRID_CELL_H = 112;
   private static final int GRID_ICON_SIZE = 16;
   private static final int GRID_SLOT_SIZE = 32;

   private record LinkHitbox(int x, int y, int width, int height, int targetChapter, int targetPage) {
      boolean contains(double mx, double my) {
         return mx >= x && mx < x + width && my >= y && my < y + height;
      }
   }

   private record GridHitbox(int x, int y, int width, int height, int targetChapter, int targetPage) {
      boolean contains(double mx, double my) {
         return mx >= x && mx < x + width && my >= y && my < y + height;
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

   private record SubPage(List<Line> lines, boolean showImage, int recipeStart, int recipeEnd) {
      boolean showRecipeAndItems() { return recipeStart >= 0 && recipeEnd >= recipeStart; }
   }

   public CompendiumScreen() {
      super(Component.translatable("item.useful_ores.useful_ores_compendium"));
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   protected void init() {
      int margin = 6;
      int gap = 6;
      tabW = 100;
      panelW = Math.min(340, this.width - tabW - gap - margin * 2);
      if (panelW < 250) {
         tabW = 70;
         panelW = Math.min(340, this.width - tabW - gap - margin * 2);
      }
      panelW = Math.max(160, panelW);
      panelH = Math.max(110, Math.min(240, this.height - 70));
      panelX = (this.width - panelW) / 2;
      int minPanelX = margin + tabW + gap;
      if (panelX < minPanelX) panelX = minPanelX;
      panelY = (this.height - panelH) / 2;

      chapterIndex = Math.min(chapterIndex, CompendiumData.CHAPTERS.size() - 1);
      pageIndex = 0;
      subPageIndex = 0;
      subPages = List.of();

      rebuildButtons();
   }

   private static String chapterTranslationKey(String name) {
      return switch (name) {
         case "Ores & Materials" -> "compendium.chapter.ores_materials";
         case "Redstone" -> "compendium.chapter.redstone";
         case "Tools & Combat" -> "compendium.chapter.tools_combat";
         case "Utility" -> "compendium.chapter.utility";
         case "Misc" -> "compendium.chapter.misc";
         default -> "compendium.chapter.misc";
      };
   }

   private void rebuildButtons() {
      this.clearWidgets();
      tabButtons.clear();
      chartTabButtons.clear();
      chartFullscreenButtons.clear();

      List<CompendiumData.Chapter> chapters = CompendiumData.CHAPTERS;
      int tabH = Math.max(12, Math.min(20, (panelH - (chapters.size() - 1) * 4) / chapters.size()));
      int tabX = panelX - tabW - 6;
      for (int i = 0; i < chapters.size(); i++) {
         int idx = i;
         Component label = Component.translatable(chapterTranslationKey(chapters.get(i).name));
         tabButtons.add(this.addRenderableWidget(Button.builder(label, btn -> navigateTo(idx, 0))
            .bounds(tabX, panelY + i * (tabH + 4), tabW, tabH).build()));
      }

      int navY = panelY + panelH + 8;
      int bw = Math.min(70, (panelW - 12) / 4);

      backButton = this.addRenderableWidget(Button.builder(Component.translatable("compendium.button.back"), btn -> openGrid(chapterIndex))
         .bounds(panelX, navY, bw, 20).build());

      prevButton = this.addRenderableWidget(Button.builder(Component.translatable("compendium.button.previous"), btn -> previousSubPage()).bounds(panelX + bw + 4, navY, bw, 20).build());

      nextButton = this.addRenderableWidget(Button.builder(Component.translatable("compendium.button.next"), btn -> nextSubPage()).bounds(panelX + panelW - bw * 2 - 4, navY, bw, 20).build());

      doneButton = this.addRenderableWidget(Button.builder(Component.translatable("compendium.button.done"), btn -> this.onClose())
         .bounds(panelX + panelW - bw, navY, bw, 20).build());

      String[] chartLabels = {"Overworld", "The Nether", "The End"};
      int cw = Math.max(40, (panelW - 24 - 8) / 3);
      int cy = panelY + 26;
      for (int i = 0; i < chartLabels.length; i++) {
         int idx = i;
         chartTabButtons.add(this.addRenderableWidget(Button.builder(Component.literal(chartLabels[i]), btn -> {
            chartIndex = idx;
            updateNavButtonStates();
         }).bounds(panelX + 12 + i * (cw + 4), cy, cw, 16).build()));
      }

      int fbw = 84;
      int totalFw = 4 * fbw + 3 * 4;
      int fx0 = Math.max(8, (this.width - totalFw) / 2);
      for (int i = 0; i < chartLabels.length; i++) {
         int idx = i;
         chartFullscreenButtons.add(this.addRenderableWidget(Button.builder(Component.literal(chartLabels[i]), btn -> {
            chartIndex = idx;
            updateNavButtonStates();
         }).bounds(fx0 + i * (fbw + 4), 6, fbw, 20).build()));
      }
      chartFullscreenCloseButton = this.addRenderableWidget(Button.builder(Component.literal("Close"), btn -> {
         chartFullscreen = false;
         updateNavButtonStates();
      }).bounds(fx0 + 3 * (fbw + 4), 6, fbw, 20).build());

      updateNavButtonStates();
   }

   private void updateNavButtonStates() {
      CompendiumData.Page page = currentPage();
      boolean isChartPage = pageIndex > 0 && page != null && page.charts != null && !page.charts.isEmpty();
      if (!isChartPage) {
         chartFullscreen = false;
      } else {
         chartIndex = Math.max(0, Math.min(chartIndex, page.charts.size() - 1));
      }

      boolean detail = pageIndex > 0 && !subPages.isEmpty();
      int last = detail ? subPages.size() - 1 : -1;
      subPageIndex = detail ? Math.max(0, Math.min(subPageIndex, last)) : 0;

      for (Button b : tabButtons) {
         b.setVisible(!chartFullscreen);
         b.active = !chartFullscreen;
      }
      if (doneButton != null) {
         doneButton.setVisible(!chartFullscreen);
         doneButton.active = !chartFullscreen;
      }
      if (backButton != null) {
         backButton.setVisible(!chartFullscreen && pageIndex > 0);
         backButton.active = !chartFullscreen && pageIndex > 0;
      }
      if (prevButton != null) {
         prevButton.setVisible(!chartFullscreen && !isChartPage && detail && last > 0);
         prevButton.active = !chartFullscreen && !isChartPage && detail && subPageIndex > 0;
      }
      if (nextButton != null) {
         nextButton.setVisible(!chartFullscreen && !isChartPage && detail && last > 0);
         nextButton.active = !chartFullscreen && !isChartPage && detail && subPageIndex < last;
      }
      for (int i = 0; i < chartTabButtons.size(); i++) {
         boolean vis = !chartFullscreen && isChartPage && i < page.charts.size();
         Button b = chartTabButtons.get(i);
         b.setVisible(vis);
         b.active = vis && i != chartIndex;
      }
      for (int i = 0; i < chartFullscreenButtons.size(); i++) {
         boolean vis = chartFullscreen && isChartPage && i < page.charts.size();
         Button b = chartFullscreenButtons.get(i);
         b.setVisible(vis);
         b.active = vis && i != chartIndex;
      }
      if (chartFullscreenCloseButton != null) {
         chartFullscreenCloseButton.setVisible(chartFullscreen);
         chartFullscreenCloseButton.active = chartFullscreen;
      }
   }

   private void openGrid(int chapter) {
      if (chapter < 0 || chapter >= CompendiumData.CHAPTERS.size()) return;
      chapterIndex = chapter; pageIndex = 0; subPageIndex = 0; subPages = List.of(); gridScroll = 0;
      chartFullscreen = false; chartIndex = 0;
      updateNavButtonStates();
   }

   private void openDetail(int chapter, int page) {
      if (chapter < 0 || chapter >= CompendiumData.CHAPTERS.size()) return;
      List<CompendiumData.Page> pages = currentChapterAt(chapter).pages;
      if (page <= 0 || page >= pages.size()) { openGrid(chapter); return; }
      chapterIndex = chapter; pageIndex = page; gridScroll = 0; subPageIndex = 0;
      chartFullscreen = false; chartIndex = 0;
      subPages = buildSubPages(pages.get(page), Math.max(1, panelW - 24));
      updateNavButtonStates();
   }

   private void nextSubPage() {
      if (pageIndex <= 0 || subPages.isEmpty()) { updateNavButtonStates(); return; }
      int last = subPages.size() - 1;
      if (subPageIndex < last) subPageIndex++;
      updateNavButtonStates();
   }

   private void previousSubPage() {
      if (pageIndex <= 0 || subPages.isEmpty()) { updateNavButtonStates(); return; }
      if (subPageIndex > 0) subPageIndex--;
      updateNavButtonStates();
   }

   private void navigateTo(int chapter, int page) {
      if (page <= 0) openGrid(chapter); else openDetail(chapter, page);
   }

   private CompendiumData.Chapter currentChapterAt(int chapter) {
      return CompendiumData.CHAPTERS.get(chapter);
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

   private CompendiumData.Chapter currentChapter() {
      return CompendiumData.CHAPTERS.get(chapterIndex);
   }

   private CompendiumData.Page currentPage() {
      if (CompendiumData.CHAPTERS.isEmpty()) return null;
      chapterIndex = Math.max(0, Math.min(chapterIndex, CompendiumData.CHAPTERS.size() - 1));
      List<CompendiumData.Page> pages = currentChapter().pages;
      if (pages.isEmpty()) return null;
      pageIndex = Math.max(0, Math.min(pageIndex, pages.size() - 1));
      return pages.get(pageIndex);
   }

   private static List<Word> tokenize(String paragraph) {
      List<Word> words = new ArrayList<>();
      Matcher m = LINK_PATTERN.matcher(paragraph);
      int last = 0;
      while (m.find()) {
         addPlainWords(words, paragraph.substring(last, m.start()));
         String label = m.group(1);
         int[] target = findPage(m.group(2), m.group(3));
         int targetChapter = target != null ? target[0] : -1;
         int targetPage = target != null ? target[1] : -1;
         for (String w : label.split(" ")) {
            if (!w.isEmpty()) words.add(new Word(w, targetChapter, targetPage));
         }
         last = m.end();
      }
      addPlainWords(words, paragraph.substring(last));
      return words;
   }

   private static void addPlainWords(List<Word> out, String text) {
      for (String w : text.split(" ")) {
         if (!w.isEmpty()) out.add(new Word(w, -1, -1));
      }
   }

   private List<Line> wrapParagraphs(List<String> paragraphs, int textWidth) {
      List<Line> lines = new ArrayList<>();
      int spaceWidth = this.font.width(" ");
      for (int p = 0; p < paragraphs.size(); p++) {
         List<Word> words = tokenize(paragraphs.get(p));
         List<Word> currentLine = new ArrayList<>();
         int lineWidth = 0;
         for (Word word : words) {
            int wordWidth = this.font.width(word.text());
            if (!currentLine.isEmpty() && lineWidth + spaceWidth + wordWidth > textWidth) {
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
      StringBuilder current = new StringBuilder();
      for (String word : text.split(" ")) {
         if (word.isEmpty()) continue;
         String candidate = current.isEmpty() ? word : current + " " + word;
         if (this.font.width(candidate) <= maxWidth) {
            current = new StringBuilder(candidate);
         } else {
            if (!current.isEmpty()) {
               lines.add(current.toString());
               current = new StringBuilder();
            }
            if (this.font.width(word) > maxWidth) {
               String remaining = word;
               while (this.font.width(remaining) > maxWidth) {
                  String chunk = this.font.plainSubstrByWidth(remaining, maxWidth);
                  if (chunk.isEmpty()) break;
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
      String second = String.join(" ", wrapped.subList(1, wrapped.size()));
      if (this.font.width(second) > maxWidth) {
         second = this.font.plainSubstrByWidth(second, maxWidth - this.font.width("..")) + "..";
      }
      return new String[]{first, second};
   }

   private static final Identifier BANNER_TEXTURE =
      Identifier.fromNamespaceAndPath("useful_ores", "textures/gui/compendium/mod_banner.png");

   private static final Identifier BREWING_STAND_TEXTURE =
      Identifier.fromNamespaceAndPath("minecraft", "textures/gui/container/brewing_stand.png");

   private static final int BREW_PANEL_W = 176;
   private static final int BREW_PANEL_H = 82;
   private static final int BREW_FUEL_X = 17, BREW_FUEL_Y = 17;
   private static final int BREW_INGREDIENT_X = 79, BREW_INGREDIENT_Y = 17;
   private static final int[] BREW_BOTTLE_X = {56, 79, 102};
   private static final int[] BREW_BOTTLE_Y = {51, 57, 51};
   private static final String BLAZE_POWDER = "minecraft:blaze_powder";

   private static final int BREW_CYCLE_MS = 1500;

   private record PotionPair(Holder<Potion> a, Holder<Potion> b) {}

   private static final List<PotionPair> VIAL_EXAMPLE_PAIRS = List.of(
      new PotionPair(Potions.FIRE_RESISTANCE, Potions.WATER_BREATHING),
      new PotionPair(Potions.STRENGTH, Potions.SWIFTNESS),
      new PotionPair(Potions.REGENERATION, Potions.HEALING)
   );

   private record VialCycleFrame(List<ItemStack> bottleStacks, ItemStack outputStack) {}

   private static int nonNullBottleCount(String[] bottles) {
      int count = 0;
      for (String b : bottles) {
         if (b != null) count++;
      }
      return count;
   }

   private static Item resolveItem(String itemId) {
      Identifier id = Identifier.tryParse(itemId);
      return id != null ? BuiltInRegistries.ITEM.getValue(id) : null;
   }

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

   private static final int BANNER_NATIVE_W = 897;
   private static final int BANNER_NATIVE_H = 285;

   private static int bannerHeight(int textWidth) {
      return Math.max(1, textWidth * BANNER_NATIVE_H / BANNER_NATIVE_W);
   }

   private List<SubPage> buildSubPages(CompendiumData.Page page, int textWidth) {
      List<String> paragraphs = page.textFile != null
         ? CompendiumTextLoader.getParagraphs(page.textFile)
         : page.paragraphs;
      List<Line> allLines = wrapParagraphs(paragraphs, textWidth);

      int lineUnit = this.font.lineHeight + 2;
      int topInset = 12;
      int titleHeight = this.font.lineHeight + 8;
      int bottomMargin = 22;
      int availableHeight = panelH - topInset - titleHeight - bottomMargin;
      int firstImageHeight = page.imageId != null
         ? Math.max(1, page.imageHeight * Math.min(page.imageWidth, textWidth) / page.imageWidth)
         : bannerHeight(textWidth);
      int firstImageGap = 8;

      List<SubPage> result = new ArrayList<>();
      int i = 0;
      boolean first = true;
      while (i < allLines.size()) {
         int imageReserve = first ? firstImageHeight + firstImageGap : 0;
         int capacityHeight = availableHeight - imageReserve;
         int linesPerPage = Math.max(1, capacityHeight / lineUnit);
         int end = Math.min(allLines.size(), i + linesPerPage);
         result.add(new SubPage(new ArrayList<>(allLines.subList(i, end)), first, -1, -1));
         i = end;
         first = false;
      }
      if (result.isEmpty()) result.add(new SubPage(List.of(), true, -1, -1));

      List<CompendiumData.Recipe> recipes = page.recipes != null && !page.recipes.isEmpty()
         ? page.recipes
         : (page.recipe != null ? List.of(page.recipe) : List.of());
      if (!recipes.isEmpty() || (page.showItemNames && !page.itemIds.isEmpty())) {

         SubPage last = result.get(result.size() - 1);
         boolean lastIsAlsoFirst = result.size() == 1;
         int lastImageReserve = lastIsAlsoFirst ? firstImageHeight + firstImageGap : 0;
         int lastUsedHeight = last.lines().size() * lineUnit + lastImageReserve;
         int lastRemaining = availableHeight - lastUsedHeight;
         int totalBlockHeight = recipeAndItemsHeight(page, textWidth);

         if (totalBlockHeight > 0 && totalBlockHeight <= lastRemaining) {
            result.set(result.size() - 1,
               new SubPage(last.lines(), last.showImage(), 0, recipes.size()));
         } else {

            boolean hasBrewing = recipes.stream().anyMatch(r -> r.type == CompendiumData.Recipe.Type.BREWING);
            int colsForPaging = hasBrewing ? 1 : 2;
            int rowH = recipeGroupRowHeight();
            int rowsPerPage = Math.max(1, (availableHeight - this.font.lineHeight - 12) / rowH);
            int recipesPerPage = rowsPerPage * colsForPaging;
            if (!recipes.isEmpty()) {
               for (int start = 0; start < recipes.size(); start += recipesPerPage) {
                  int end = Math.min(recipes.size(), start + recipesPerPage);
                  result.add(new SubPage(List.of(), false, start, end));
               }
            } else {
               result.add(new SubPage(List.of(), false, 0, 0));
            }
         }
      }
      return result;
   }

   private int recipeAndItemsHeight(CompendiumData.Page page, int width) {
      List<CompendiumData.Recipe> recipes = page.recipes != null && !page.recipes.isEmpty()
         ? page.recipes
         : (page.recipe != null ? List.of(page.recipe) : List.of());
      int height = 0;
      if (!recipes.isEmpty()) {
         boolean hasBrewing = recipes.stream().anyMatch(r -> r.type == CompendiumData.Recipe.Type.BREWING);
         int cols = (recipes.size() >= 2 && !hasBrewing) ? 2 : 1;
         int rows = (int)Math.ceil(recipes.size() / (double)cols);
         height += this.font.lineHeight + 4 + rows * recipeGroupRowHeight() + 8;
      }
      if (page.showItemNames && !page.itemIds.isEmpty()) {
         if (height > 0) height += 2;
         height += itemNameRowHeight(page.itemIds, width);
      }
      return height;
   }

   private int recipeGroupRowHeight() {
      return this.font.lineHeight + 4 + Math.max(RECIPE_CELL * 3, BREW_PANEL_H) + 8;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor graphics) {
      linkHitboxes.clear();
      gridHitboxes.clear();
      hoveredRecipeStack = ItemStack.EMPTY;
      chartBoxW = 0;
      chartBoxH = 0;
      currentMouseX = graphics.mouseX();
      currentMouseY = graphics.mouseY();

      CompendiumData.Page page = currentPage();
      if (chartFullscreen && page != null && page.charts != null && !page.charts.isEmpty()) {
         graphics.fill(0, 0, this.width, this.height, 0xE6080A10);
         CompendiumData.ChartEntry chart = page.charts.get(Math.max(0, Math.min(chartIndex, page.charts.size() - 1)));
         Identifier imgId = Identifier.tryParse(chart.imageId());
         int availW = Math.max(80, this.width - 16);
         int availH = Math.max(60, this.height - 48);
         int cw = availW;
         int ch = Math.max(1, chart.height() * cw / chart.width());
         if (ch > availH) {
            ch = availH;
            cw = Math.max(1, chart.width() * ch / chart.height());
         }
         int cx = (this.width - cw) / 2;
         int cy = 32 + (availH - ch) / 2;
         chartBoxX = cx; chartBoxY = cy; chartBoxW = cw; chartBoxH = ch;
         graphics.fill(cx - 2, cy - 2, cx + cw + 2, cy + ch + 2, 0xFF4A5068);
         if (imgId != null) {
            graphics.blit(GuiPipeline.TEXTURED, imgId, cx, cy, 0.0F, 0.0F, cw, ch, cw, ch);
         }
         String hint = "Click anywhere or press ESC to return to book";
         graphics.text(this.font, Component.literal(hint),
            (this.width - this.font.width(hint)) / 2, this.height - 12, 0xFFC0C8E0, false);
         return;
      }

      graphics.fillGradient(0, 0, this.width, this.height, -1072689136, -804253680);

      drawBevel(graphics, panelX, panelY, panelW, panelH, PANEL_BG, PANEL_BEVEL_LIGHT, PANEL_BEVEL_DARK);
      graphics.fill(panelX - 1, panelY - 1, panelX + panelW + 1, panelY, PANEL_OUTER_BORDER);
      graphics.fill(panelX - 1, panelY + panelH, panelX + panelW + 1, panelY + panelH + 1, PANEL_OUTER_BORDER);
      graphics.fill(panelX - 1, panelY, panelX, panelY + panelH, PANEL_OUTER_BORDER);
      graphics.fill(panelX + panelW, panelY, panelX + panelW + 1, panelY + panelH, PANEL_OUTER_BORDER);

      int textX = panelX + 12;
      int textY = panelY + 12;
      int textWidth = panelW - 24;

      graphics.text(this.font, localizedPageTitle(page.title), textX, textY, TITLE_COLOR, false);
      textY += this.font.lineHeight + 8;

      if (page.gridEntries != null) {
         int gridBottom = panelY + panelH - 8;
         renderGrid(graphics, page.gridEntries, textX, textY, textWidth, gridBottom, currentMouseX, currentMouseY);
      } else if (page.charts != null && !page.charts.isEmpty()) {
         renderChartPage(graphics, page, textX, panelY + 46, textWidth, currentMouseX, currentMouseY);
      } else {
         renderSubPage(graphics, page, textX, textY, textWidth, currentMouseX, currentMouseY);
         if (!hoveredRecipeStack.isEmpty()) {
            graphics.setTooltipForNextFrame(this.font, hoveredRecipeStack, currentMouseX, currentMouseY);
         }

         if (subPages.size() > 1) {
            String counter = (subPageIndex + 1) + " / " + subPages.size();
            graphics.text(this.font, Component.literal(counter),
               panelX + panelW - this.font.width(counter) - 8, panelY + panelH - 12, COUNTER_COLOR, false);
         }
      }
   }

   private void renderSubPage(GuiGraphicsExtractor graphics, CompendiumData.Page page,
                               int textX, int textY, int textWidth, int mouseX, int mouseY) {
      if (subPages.isEmpty()) return;
      if (subPageIndex < 0 || subPageIndex >= subPages.size()) {
         subPageIndex = Math.max(0, Math.min(subPageIndex, subPages.size() - 1));
      }
      SubPage sub = subPages.get(subPageIndex);

      if (sub.showImage()) {
         if (page.imageId != null) {
            Identifier imgId = Identifier.tryParse(page.imageId);
            if (imgId != null) {

               int destW = Math.min(page.imageWidth, textWidth);
               int destH = Math.max(1, page.imageHeight * destW / page.imageWidth);
               graphics.enableScissor(textX, textY,
                  Math.min(textX + destW, panelX + panelW - 8),
                  panelY + panelH - 8);
               graphics.blit(GuiPipeline.TEXTURED, imgId, textX, textY, 0.0F, 0.0F,
                  destW, destH, destW, destH);
               graphics.disableScissor();
               textY += destH + 8;
            }
         } else {
            int bh = bannerHeight(textWidth);
            drawModBanner(graphics, textX, textY, textWidth, bh);
            textY += bh + 8;
         }
      }

      int spaceWidth = this.font.width(" ");
      for (Line line : sub.lines()) {
         if (line.blank()) {
            textY += this.font.lineHeight + 2;
            continue;
         }
         int lineX = textX;
         for (Word word : line.words()) {
            int wordWidth = this.font.width(word.text());
            if (word.isLink()) {
               boolean hovered = mouseX >= lineX && mouseX < lineX + wordWidth
                  && mouseY >= textY && mouseY < textY + this.font.lineHeight;
               int color = hovered ? LINK_HOVER_COLOR : LINK_COLOR;
               graphics.text(this.font,
                  Component.literal(word.text()).withStyle(ChatFormatting.UNDERLINE),
                  lineX, textY, color, false);
               linkHitboxes.add(new LinkHitbox(lineX, textY, wordWidth, this.font.lineHeight,
                  word.linkChapter(), word.linkPage()));
            } else {
               graphics.text(this.font, Component.literal(word.text()), lineX, textY, BODY_COLOR, false);
            }
            lineX += wordWidth + spaceWidth;
         }
         textY += this.font.lineHeight + 2;
      }

      if (sub.showRecipeAndItems()) {
         List<CompendiumData.Recipe> allRecipes = page.recipes != null && !page.recipes.isEmpty()
            ? page.recipes : (page.recipe != null ? List.of(page.recipe) : List.of());
         int start = Math.max(0, Math.min(sub.recipeStart(), allRecipes.size()));
         int end = Math.max(start, Math.min(sub.recipeEnd(), allRecipes.size()));
         List<CompendiumData.Recipe> recipes = allRecipes.subList(start, end);
         if (!recipes.isEmpty()) textY += renderRecipeGroup(graphics, recipes, textX, textY, textWidth);
         if (page.showItemNames && !page.itemIds.isEmpty() && sub.recipeEnd() >= allRecipes.size()) {
            if (!recipes.isEmpty()) textY += 2;
            renderItemNameRow(graphics, page.itemIds, textX, textY, textWidth);
         }
      }
   }

   private void drawModBanner(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
      graphics.enableScissor(x, y, x + width, y + height);
      graphics.blit(GuiPipeline.TEXTURED, BANNER_TEXTURE,
         x, y, 0.0F, 0.0F,
         width, height,
         width, height);
      graphics.disableScissor();
   }

   private int renderItemNameRow(GuiGraphicsExtractor graphics, List<String> itemIds, int x, int y, int width) {
      List<String> names = new ArrayList<>();
      for (String itemId : itemIds) {
         Identifier id = Identifier.tryParse(itemId);
         if (id == null) continue;
         Item item = BuiltInRegistries.ITEM.getValue(id);
         if (item == null) continue;
         names.add(Component.translatable(item.getDescriptionId()).getString());
      }
      if (names.isEmpty()) return 0;

      String joined = String.join("  •  ", names);
      List<String> lines = wrapPlainText(joined, width);
      for (String line : lines) {
         graphics.text(this.font, Component.literal(line), x, y, TITLE_COLOR, false);
         y += this.font.lineHeight + 2;
      }
      return lines.size() * (this.font.lineHeight + 2);
   }

   private int itemNameRowHeight(List<String> itemIds, int width) {
      List<String> names = new ArrayList<>();
      for (String itemId : itemIds) {
         Identifier id = Identifier.tryParse(itemId);
         if (id == null) continue;
         Item item = BuiltInRegistries.ITEM.getValue(id);
         if (item == null) continue;
         names.add(Component.translatable(item.getDescriptionId()).getString());
      }
      if (names.isEmpty()) return 0;
      String joined = String.join("  •  ", names);
      return wrapPlainText(joined, width).size() * (this.font.lineHeight + 2);
   }

   private static final int RECIPE_CELL = 18;

   private int renderRecipeGroup(GuiGraphicsExtractor graphics, List<CompendiumData.Recipe> recipes, int x, int y, int width) {

      boolean hasBrewing = recipes.stream().anyMatch(r -> r.type == CompendiumData.Recipe.Type.BREWING);
      int cols = (recipes.size() >= 2 && !hasBrewing) ? 2 : 1;
      int colW = width / cols;
      int rowH = recipeGroupRowHeight();
      for (int n = 0; n < recipes.size(); n++) {
         int col = n % cols;
         int row = n / cols;
         int rx = x + col * colW;
         int ry = y + row * rowH;

         renderRecipeCompact(graphics, recipes.get(n), rx, ry, colW, cols == 1);
      }
      int rows = (int)Math.ceil(recipes.size() / (double)cols);
      return rows * rowH;
   }

   private void renderRecipeCompact(GuiGraphicsExtractor graphics, CompendiumData.Recipe recipe, int x, int y, int width, boolean leftAlign) {
      String outName = labelForItem(recipe.outputItemId);
      String[] nameLines = wrapLabelTwoLines(outName, width - 4);
      int nameY = y;
      for (String line : nameLines) {
         int lineX = x;
         if (!leftAlign) {
            int w = this.font.width(line);
            lineX = x + Math.max(0, (width - w) / 2);
         }
         graphics.text(this.font, Component.literal(line), lineX, nameY, LABEL_COLOR, false);
         nameY += this.font.lineHeight + 1;
      }
      int gridY = y + this.font.lineHeight * 2 + 3;
      if (recipe.type == CompendiumData.Recipe.Type.SMELTING) {
         drawRecipeSlot(graphics, recipe.smeltingInput, x + 2, gridY + RECIPE_CELL);
         int arrowX = x + RECIPE_CELL + 6;
         graphics.text(this.font, Component.literal("→"), arrowX, gridY + RECIPE_CELL + 2, BODY_COLOR, false);
         drawRecipeSlot(graphics, recipe.outputItemId, arrowX + 18, gridY + RECIPE_CELL);
      } else if (recipe.type == CompendiumData.Recipe.Type.BREWING) {
         int bx = x + 2;

         graphics.blit(GuiPipeline.TEXTURED, BREWING_STAND_TEXTURE, bx, gridY,
            0.0F, 0.0F, BREW_PANEL_W, BREW_PANEL_H, 256, 256);

         placeStandItem(graphics, BLAZE_POWDER, bx + BREW_FUEL_X, gridY + BREW_FUEL_Y);
         placeStandItem(graphics, recipe.brewingIngredient, bx + BREW_INGREDIENT_X, gridY + BREW_INGREDIENT_Y);

         int arrowX = bx + BREW_PANEL_W + 6;
         int arrowY = gridY + (BREW_PANEL_H - this.font.lineHeight) / 2;
         graphics.text(this.font, Component.literal("→"), arrowX, arrowY, BODY_COLOR, false);

         VialCycleFrame cycle = vialCycleFor(recipe);
         if (cycle != null) {

            if (cycle.bottleStacks().size() == 3) {
               placeStandItem(graphics, cycle.bottleStacks().get(0), bx + BREW_BOTTLE_X[0], gridY + BREW_BOTTLE_Y[0]);
               placeStandItem(graphics, cycle.bottleStacks().get(1), bx + BREW_BOTTLE_X[1], gridY + BREW_BOTTLE_Y[1]);
               placeStandItem(graphics, cycle.bottleStacks().get(2), bx + BREW_BOTTLE_X[2], gridY + BREW_BOTTLE_Y[2]);
            } else {
               placeStandItem(graphics, cycle.bottleStacks().get(0), bx + BREW_BOTTLE_X[1], gridY + BREW_BOTTLE_Y[1]);
            }
            drawRecipeSlotStack(graphics, cycle.outputStack(), arrowX + 12, arrowY - 1);
         } else {

            if (nonNullBottleCount(recipe.brewingBottles) == 3) {
               for (int i = 0; i < 3; i++) {
                  placeStandItem(graphics, recipe.brewingBottles[i], bx + BREW_BOTTLE_X[i], gridY + BREW_BOTTLE_Y[i]);
               }
            } else {
               for (String bottle : recipe.brewingBottles) {
                  if (bottle != null) {
                     placeStandItem(graphics, bottle, bx + BREW_BOTTLE_X[1], gridY + BREW_BOTTLE_Y[1]);
                     break;
                  }
               }
            }
            drawRecipeSlot(graphics, recipe.outputItemId, arrowX + 12, arrowY - 1);
         }
      } else {
         int gx = x + 2;
         for (int i = 0; i < 9; i++) {
            int col = i % 3, row = i / 3;
            drawRecipeSlot(graphics, recipe.grid[i], gx + col * RECIPE_CELL, gridY + row * RECIPE_CELL);
         }
         int arrowX = gx + RECIPE_CELL * 3 + 6;
         graphics.text(this.font, Component.literal("→"), arrowX, gridY + RECIPE_CELL + 2, BODY_COLOR, false);
         drawRecipeSlot(graphics, recipe.outputItemId, arrowX + 18, gridY + RECIPE_CELL);
      }
   }

   private int renderRecipe(GuiGraphicsExtractor graphics, CompendiumData.Recipe recipe, int x, int y) {
      graphics.text(this.font, Component.translatable("compendium.recipe"), x, y, TITLE_COLOR, false);
      int gridY = y + this.font.lineHeight + 4;

      int gridWidth;
      if (recipe.type == CompendiumData.Recipe.Type.SMELTING) {
         gridWidth = RECIPE_CELL;
         drawRecipeSlot(graphics, recipe.smeltingInput, x, gridY + RECIPE_CELL);
      } else if (recipe.type == CompendiumData.Recipe.Type.BREWING) {
         gridWidth = RECIPE_CELL * 3;
         drawRecipeSlot(graphics, recipe.brewingIngredient, x + RECIPE_CELL, gridY);
         for (int i = 0; i < 3; i++) {
            drawRecipeSlot(graphics, recipe.brewingBottles[i], x + i * RECIPE_CELL, gridY + RECIPE_CELL);
         }
      } else {
         gridWidth = RECIPE_CELL * 3;
         for (int i = 0; i < 9; i++) {
            int col = i % 3;
            int row = i / 3;
            drawRecipeSlot(graphics, recipe.grid[i], x + col * RECIPE_CELL, gridY + row * RECIPE_CELL);
         }
      }

      String arrow = "=>";
      int arrowX = x + gridWidth + 6;
      int arrowY = gridY + RECIPE_CELL + (RECIPE_CELL - this.font.lineHeight) / 2;
      graphics.text(this.font, Component.literal(arrow), arrowX, arrowY, BODY_COLOR, false);

      int outX = arrowX + this.font.width(arrow) + 8;
      int outY = gridY + RECIPE_CELL;
      drawRecipeSlot(graphics, recipe.outputItemId, outX, outY);
      if (recipe.outputCount > 1) {
         Identifier outId = Identifier.tryParse(recipe.outputItemId);
         Item outItem = outId != null ? BuiltInRegistries.ITEM.getValue(outId) : null;
         if (outItem != null) {
            graphics.itemDecorations(this.font, new ItemStack(outItem, recipe.outputCount), outX, outY);
         }
      }

      return recipeVisualHeight(recipe);
   }

   private int recipeVisualHeight(CompendiumData.Recipe recipe) {
      int gridRows = switch (recipe.type) {
         case SMELTING -> 1;
         case BREWING -> 2;
         case CRAFTING -> 3;
      };
      return this.font.lineHeight + 4 + (gridRows * RECIPE_CELL) + 8;
   }

   private void drawRecipeSlot(GuiGraphicsExtractor graphics, String itemId, int x, int y) {
      Item item = itemId != null ? resolveItem(itemId) : null;
      drawRecipeSlotStack(graphics, item != null ? new ItemStack(item) : ItemStack.EMPTY, x, y);
   }

   private void drawRecipeSlotStack(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
      drawSlot(graphics, x, y, RECIPE_CELL, RECIPE_CELL, false);
      if (stack == null || stack.isEmpty()) return;
      graphics.item(stack, x + 1, y + 1);
      if (currentMouseX >= x && currentMouseX < x + RECIPE_CELL
            && currentMouseY >= y && currentMouseY < y + RECIPE_CELL) {
         hoveredRecipeStack = stack;
      }
   }

   private void placeStandItem(GuiGraphicsExtractor graphics, String itemId, int x, int y) {
      if (itemId == null) return;
      Item item = resolveItem(itemId);
      if (item == null) return;
      placeStandItem(graphics, new ItemStack(item), x, y);
   }

   private void placeStandItem(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
      if (stack == null || stack.isEmpty()) return;
      graphics.item(stack, x, y);
      if (currentMouseX >= x && currentMouseX < x + 16
            && currentMouseY >= y && currentMouseY < y + 16) {
         hoveredRecipeStack = stack;
      }
   }

   private void drawBevel(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int fill, int light, int dark) {
      graphics.fill(x, y, x + w, y + h, fill);
      graphics.fill(x, y, x + w, y + 2, light);
      graphics.fill(x, y, x + 2, y + h, light);
      graphics.fill(x, y + h - 2, x + w, y + h, dark);
      graphics.fill(x + w - 2, y, x + w, y + h, dark);
   }

   private void drawSlot(GuiGraphicsExtractor graphics, int x, int y, int w, int h, boolean hovered) {
      int fill = hovered ? SLOT_HOVER_BG : SLOT_BG;
      graphics.fill(x, y, x + w, y + h, fill);
      graphics.fill(x, y, x + w, y + 1, SLOT_BEVEL_DARK);
      graphics.fill(x, y, x + 1, y + h, SLOT_BEVEL_DARK);
      graphics.fill(x, y + h - 1, x + w, y + h, SLOT_BEVEL_LIGHT);
      graphics.fill(x + w - 1, y, x + w, y + h, SLOT_BEVEL_LIGHT);
   }

   private void renderGrid(GuiGraphicsExtractor graphics, List<CompendiumData.GridEntry> entries,
                           int areaX, int areaTop, int areaWidth, int areaBottom,
                           int mouseX, int mouseY) {

      int columns = Math.min(2, Math.max(1, areaWidth / GRID_CELL_W));
      int gridWidth = columns * GRID_CELL_W;
      int startX = areaX + Math.max(0, (areaWidth - gridWidth) / 2);
      graphics.enableScissor(areaX, areaTop, areaX + areaWidth, areaBottom);

      int col = 0, row = 0;
      for (CompendiumData.GridEntry entry : entries) {
         int cellX = startX + col * GRID_CELL_W;
         int cellY = areaTop + row * GRID_CELL_H - gridScroll;
         if (cellY + GRID_CELL_H >= areaTop && cellY <= areaBottom) {
            boolean hovered = mouseX >= cellX && mouseX < cellX + GRID_CELL_W
               && mouseY >= cellY && mouseY < cellY + GRID_CELL_H
               && mouseY >= areaTop && mouseY < areaBottom;
            drawSlot(graphics, cellX + 2, cellY + 2, GRID_CELL_W - 4, GRID_CELL_H - 4, hovered);

            List<String> ids = entry.itemIds != null && !entry.itemIds.isEmpty()
               ? entry.itemIds : List.of(entry.itemId);
            if (ids.size() <= 5) {
               int iconBox = 20;
               int totalH = ids.size() * iconBox;
               int sy = cellY + 8 + Math.max(0, (GRID_CELL_H - 34 - totalH) / 2);
               for (int n = 0; n < ids.size(); n++) {
                  int sx = cellX + 8;
                  int by = sy + n * iconBox;
                  drawSlot(graphics, sx, by, iconBox, iconBox, hovered);
                  Item item = itemFromId(ids.get(n));
                  if (item != null) graphics.item(new ItemStack(item), sx + 2, by + 2);
               }
               String label = entry.label != null ? localizedPageTitleText(entry.label) : labelForItem(ids.get(0));
               renderTileLabel(graphics, label, cellX + 32, cellY + 12, GRID_CELL_W - 40, hovered);
            } else {
               int iconBox = 20;
               int colsMini = Math.min(7, ids.size());
               int rowsMini = (int)Math.ceil(ids.size() / (double)colsMini);
               int totalW = colsMini * iconBox;
               int sx0 = cellX + Math.max(2, (GRID_CELL_W - totalW) / 2);
               int sy0 = cellY + 7;
               for (int n = 0; n < ids.size(); n++) {
                  int sx = sx0 + (n % colsMini) * iconBox;
                  int sy = sy0 + (n / colsMini) * iconBox;
                  drawSlot(graphics, sx, sy, iconBox, iconBox, hovered);
                  Item item = itemFromId(ids.get(n));
                  if (item != null) graphics.item(new ItemStack(item), sx + 2, sy + 2);
               }
               String label = entry.label != null ? localizedPageTitleText(entry.label) : labelForItem(ids.get(0));
               renderTileLabel(graphics, label, cellX + 4, sy0 + rowsMini * iconBox + 4, GRID_CELL_W - 8, hovered);
            }

            int hitTop = Math.max(cellY, areaTop);
            int hitBottom = Math.min(cellY + GRID_CELL_H, areaBottom);
            if (hitBottom > hitTop) {
               gridHitboxes.add(new GridHitbox(cellX, hitTop, GRID_CELL_W, hitBottom - hitTop,
                  findChapterIndex(entry.targetChapter), findPageIndexIn(entry.targetChapter, entry.targetPage)));
            }
         }
         col++;
         if (col >= columns) { col = 0; row++; }
      }
      graphics.disableScissor();
   }

   private Item itemFromId(String id) {
      Identifier rid = Identifier.tryParse(id);
      return rid != null ? BuiltInRegistries.ITEM.getValue(rid) : null;
   }

   private String labelForItem(String id) {
      Item item = itemFromId(id);
      return item != null ? Component.translatable(item.getDescriptionId()).getString() : id;
   }

   private void renderTileLabel(GuiGraphicsExtractor graphics, String label, int x, int y, int width, boolean hovered) {
      String[] lines = wrapLabelTwoLines(label, width);
      int color = hovered ? LABEL_HOVER_COLOR : LABEL_COLOR;
      for (String line : lines) {
         int w = this.font.width(line);
         graphics.text(this.font, Component.literal(line), x + Math.max(0, (width - w) / 2), y, color, false);
         y += this.font.lineHeight + 1;
      }
   }

   private int gridContentHeight(int areaWidth) {
      CompendiumData.Page page = currentPage();
      if (page.gridEntries == null) return 0;
      int columns = Math.min(2, Math.max(1, areaWidth / GRID_CELL_W));
      int rows = (int) Math.ceil(page.gridEntries.size() / (double) columns);
      return rows * GRID_CELL_H;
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

   private void renderChartPage(GuiGraphicsExtractor graphics, CompendiumData.Page page,
                                int areaX, int areaTop, int areaWidth, int mouseX, int mouseY) {
      CompendiumData.ChartEntry chart = page.charts.get(Math.max(0, Math.min(chartIndex, page.charts.size() - 1)));
      Identifier imgId = Identifier.tryParse(chart.imageId());
      int areaBottom = panelY + panelH - 18;
      int maxW = Math.max(40, areaWidth - 4);
      int maxH = Math.max(40, areaBottom - areaTop - 4);
      int cw = maxW;
      int ch = Math.max(1, chart.height() * cw / chart.width());
      if (ch > maxH) {
         ch = maxH;
         cw = Math.max(1, chart.width() * ch / chart.height());
      }
      int cx = areaX + (areaWidth - cw) / 2;
      int cy = areaTop + (areaBottom - areaTop - ch) / 2;
      boolean hovered = mouseX >= cx && mouseX < cx + cw && mouseY >= cy && mouseY < cy + ch;
      drawSlot(graphics, cx - 2, cy - 2, cw + 4, ch + 4, hovered);
      if (imgId != null) {
         graphics.blit(GuiPipeline.TEXTURED, imgId, cx, cy, 0.0F, 0.0F, cw, ch, cw, ch);
      }
      chartBoxX = cx; chartBoxY = cy; chartBoxW = cw; chartBoxH = ch;
      String hint = "Click chart to expand fullscreen";
      graphics.text(this.font, Component.literal(hint),
         panelX + (panelW - this.font.width(hint)) / 2, panelY + panelH - 13,
         hovered ? LINK_COLOR : COUNTER_COLOR, false);
   }

   @Override
   public void onClose() {
      if (chartFullscreen) {
         chartFullscreen = false;
         updateNavButtonStates();
         return;
      }
      super.onClose();
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (chartFullscreen) {
         if (super.mouseClicked(event, doubleClick)) return true;
         chartFullscreen = false;
         updateNavButtonStates();
         return true;
      }
      double mouseX = event.x();
      double mouseY = event.y();
      if (chartBoxW > 0 && mouseX >= chartBoxX && mouseX < chartBoxX + chartBoxW
         && mouseY >= chartBoxY && mouseY < chartBoxY + chartBoxH) {
         chartFullscreen = true;
         updateNavButtonStates();
         return true;
      }
      for (LinkHitbox hitbox : linkHitboxes) {
         if (hitbox.contains(mouseX, mouseY)) {
            navigateTo(hitbox.targetChapter(), hitbox.targetPage());
            return true;
         }
      }
      for (GridHitbox hitbox : gridHitboxes) {
         if (hitbox.contains(mouseX, mouseY) && hitbox.targetChapter() >= 0 && hitbox.targetPage() >= 0) {
            navigateTo(hitbox.targetChapter(), hitbox.targetPage());
            return true;
         }
      }
      return super.mouseClicked(event, doubleClick);
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {

      CompendiumData.Page page = currentPage();
      if (page.gridEntries != null) {
         int textWidth = panelW - 24;
         int contentHeight = gridContentHeight(textWidth);
         int areaTop = panelY + 12 + this.font.lineHeight + 8;
         int areaBottom = panelY + panelH - 8;
         int viewportHeight = areaBottom - areaTop;
         int maxScroll = Math.max(0, contentHeight - viewportHeight);
         gridScroll = Math.max(0, Math.min(maxScroll, gridScroll - (int) (scrollY * GRID_CELL_H / 2)));
         return true;
      }
      return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
   }
}

