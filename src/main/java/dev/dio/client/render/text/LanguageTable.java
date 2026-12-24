/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.render.text;

import dev.dio.client.ClientContext;
import dev.dio.client.modules.client.UIModule;
import dev.dio.client.settings.NamedEntry;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import org.apache.commons.io.IOUtils;

public final class LanguageTable {
   private static final Pattern FORMAT_SPECIFIER = Pattern.compile("%(?:(\\d+)\\$)?[-#+ 0,(]*\\d*(?:\\.\\d+)?([a-zA-Z%])");
   private static final int CACHE_LIMIT = 4096;
   private static final String NO_TRANSLATION = "\u0000";
   private volatile Map<String, String> translations = Map.of();
   private volatile List<TranslationTemplate> templates = List.of();
   private final Map<String, String> translationCache = new LinkedHashMap<>(512, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
         return this.size() > LanguageTable.CACHE_LIMIT;
      }
   };

   public LanguageTable() {
      InputStream languageInput = UIModule.LanguageChoice.CHINESE.openStream();
      this.load(languageInput);
   }

   public void load(InputStream input) {
      if (input == null) {
         return;
      }
      try {
         HashMap<String, String> parsed = new HashMap<>();
         this.parseInto(parsed, IOUtils.toString(input, StandardCharsets.UTF_8));
         this.translations = parsed;
         this.templates = compileTemplates(parsed);
         synchronized (this.translationCache) {
            this.translationCache.clear();
         }
      } catch (Throwable ignoredFailure) {
      }
   }

   private void parseInto(Map<String, String> table, String languageText) {
      String sectionPrefix = "";
      for (String line : languageText.split("\n")) {
         line = line.trim();
         if (line.isEmpty()) {
            continue;
         }
         if (line.charAt(0) == '#') {
            continue;
         }
         if (line.charAt(0) == ';') {
            continue;
         }
         if (line.charAt(0) == '['
            && line.charAt(line.length() - 1) == ']'
            && line.length() > 2) {
            int sectionNameEnd = line.length() - 1;
            sectionPrefix = line.substring(1, sectionNameEnd) + ".";
            continue;
         }

         int separatorIndex = line.indexOf('=');
         if (separatorIndex == -1) {
            continue;
         }
         String untrimmedKey = line.substring(0, separatorIndex);
         String trimmedKey = untrimmedKey.trim();
         String key = (sectionPrefix + "\u0001")
            .replaceFirst("\u0001", Matcher.quoteReplacement(trimmedKey));
         String untrimmedValue = line.substring(separatorIndex + 1);
         String value = untrimmedValue.trim();
         if (value.length() >= 2
            && value.startsWith("\"")
            && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
         }
         value = value.replace("\\n", "\n");
         value = value.replace("<red>", ChatFormatting.RED.toString());
         value = value.replace("<yellow>", ChatFormatting.YELLOW.toString());
         table.put(key, value);
      }
   }

   private static List<TranslationTemplate> compileTemplates(Map<String, String> translations) {
      ArrayList<Map.Entry<String, String>> entries = new ArrayList<>();
      for (Map.Entry<String, String> entry : translations.entrySet()) {
         if (entry.getKey().startsWith("text.")) {
            entries.add(entry);
         }
      }
      entries.sort((first, second) -> Integer.compare(second.getKey().length(), first.getKey().length()));
      ArrayList<TranslationTemplate> compiled = new ArrayList<>();
      for (Map.Entry<String, String> entry : entries) {
         String source = entry.getKey().substring("text.".length());
         TranslationTemplate template = compileTemplate(source, entry.getValue());
         if (template != null) {
            compiled.add(template);
         }
      }
      return List.copyOf(compiled);
   }

   private static TranslationTemplate compileTemplate(String source, String translation) {
      StringBuilder regex = new StringBuilder("^");
      Matcher matcher = FORMAT_SPECIFIER.matcher(source);
      int lastIndex = 0;
      int placeholderCount = 0;
      while (matcher.find()) {
         regex.append(Pattern.quote(source.substring(lastIndex, matcher.start())));
         String specifier = matcher.group();
         char conversion = specifier.charAt(specifier.length() - 1);
         if (conversion == '%') {
            regex.append('%');
         } else {
            regex.append(capturePattern(conversion));
            placeholderCount++;
         }
         lastIndex = matcher.end();
      }
      if (placeholderCount == 0) {
         return null;
      }
      regex.append(Pattern.quote(source.substring(lastIndex))).append('$');
      return new TranslationTemplate(Pattern.compile(regex.toString(), Pattern.DOTALL), translation);
   }

   private static String capturePattern(char conversion) {
      return switch (Character.toLowerCase(conversion)) {
         case 'd', 'o', 'x' -> "(-?[0-9a-fA-F.,]+)";
         case 'f', 'e', 'g' -> "(-?[0-9.,]+(?:[eE][+-]?[0-9]+)?)";
         case 'b' -> "(true|false|TRUE|FALSE)";
         case 'c' -> "(.)";
         default -> "(.*?)";
      };
   }

   private static String applyTemplate(TranslationTemplate template, String text) {
      Matcher matcher = template.pattern().matcher(text);
      if (!matcher.matches()) {
         return null;
      }
      String translation = template.translation();
      Matcher specifierMatcher = FORMAT_SPECIFIER.matcher(translation);
      StringBuilder result = new StringBuilder(translation.length() + 16);
      int lastIndex = 0;
      int nextGroup = 1;
      while (specifierMatcher.find()) {
         result.append(translation, lastIndex, specifierMatcher.start());
         String specifier = specifierMatcher.group();
         char conversion = specifier.charAt(specifier.length() - 1);
         if (conversion == '%') {
            result.append('%');
         } else {
            String positional = specifierMatcher.group(1);
            int index;
            if (positional != null) {
               try {
                  index = Integer.parseInt(positional);
               } catch (NumberFormatException failure) {
                  index = -1;
               }
            } else {
               index = nextGroup++;
            }
            if (index >= 1 && index <= matcher.groupCount()) {
               result.append(matcher.group(index));
            } else {
               result.append(specifier);
            }
         }
         lastIndex = specifierMatcher.end();
      }
      result.append(translation, lastIndex, translation.length());
      return result.toString();
   }

   private String lookupText(String trimmedText) {
      synchronized (this.translationCache) {
         String cached = this.translationCache.get(trimmedText);
         if (cached != null) {
            return NO_TRANSLATION.equals(cached) ? null : cached;
         }
      }
      String result = this.translations.get("text." + trimmedText);
      if (result == null) {
         for (TranslationTemplate template : this.templates) {
            result = applyTemplate(template, trimmedText);
            if (result != null) {
               break;
            }
         }
      }
      synchronized (this.translationCache) {
         this.translationCache.put(trimmedText, result == null ? NO_TRANSLATION : result);
      }
      return result;
   }

   public String getTranslation(String key) {
      return this.translations.get(key);
   }

   public String getTranslationOrDefault(String key, String fallback) {
      return this.translations.getOrDefault(key, fallback);
   }

   public static String translate(String key, String fallback) {
      LanguageTable table = ClientContext.languageTable;
      if (table == null) {
         return fallback;
      }
      String translation = table.getTranslation(key);
      return translation == null ? fallback : translation;
   }

   public static String tr(String text) {
      if (text == null) {
         return "";
      }
      int length = text.length();
      int start = 0;
      while (start < length) {
         char character = text.charAt(start);
         if (Character.isWhitespace(character)) {
            start++;
         } else if (character == '\u00A7' && start + 1 < length) {
            start += 2;
         } else {
            break;
         }
      }
      int end = length;
      while (end > start) {
         char character = text.charAt(end - 1);
         if (Character.isWhitespace(character)) {
            end--;
         } else if (end - 2 >= start && text.charAt(end - 2) == '\u00A7') {
            end -= 2;
         } else {
            break;
         }
      }
      if (start >= end) {
         return text;
      }
      String trimmed = text.substring(start, end);
      LanguageTable table = ClientContext.languageTable;
      if (table == null) {
         return text;
      }
      String translation = table.lookupText(trimmed);
      if (translation == null) {
         return text;
      }
      if (translation.isEmpty()) {
         return preserveWhitespace(text, translation);
      }
      String prefix = text.substring(0, start);
      String suffix = text.substring(end);
      if (!prefix.isEmpty()
         && Character.isWhitespace(prefix.charAt(prefix.length() - 1))
         && Character.isWhitespace(translation.charAt(0))) {
         translation = translation.substring(1);
      }
      if (!translation.isEmpty()
         && !suffix.isEmpty()
         && Character.isWhitespace(suffix.charAt(0))
         && Character.isWhitespace(translation.charAt(translation.length() - 1))) {
         translation = translation.substring(0, translation.length() - 1);
      }
      return prefix + translation + suffix;
   }

   public static String trModuleInfo(String text) {
      if (text == null) {
         return "";
      }
      String translated = tr(text);
      if (!translated.equals(text)) {
         return translated;
      }
      String trimmed = text.trim();
      if (trimmed.isEmpty()) {
         return text;
      }
      LanguageTable table = ClientContext.languageTable;
      if (table == null) {
         return text;
      }
      String value = table.getTranslation("names.values." + trimmed);
      if (value == null) {
         return text;
      }
      return preserveWhitespace(text, value);
   }

   private static String preserveWhitespace(String original, String translation) {
      int start = 0;
      int end = original.length();
      while (start < end && original.charAt(start) <= ' ') {
         start++;
      }
      while (end > start && original.charAt(end - 1) <= ' ') {
         end--;
      }
      String prefix = original.substring(0, start);
      String suffix = original.substring(end);
      if (translation.isEmpty()) {
         if (prefix.isEmpty() && suffix.isEmpty()) {
            return "";
         }
         if (!prefix.isEmpty() && !suffix.isEmpty()) {
            return " ";
         }
         return prefix.isEmpty() ? suffix : prefix;
      }
      StringBuilder result = new StringBuilder(prefix.length() + translation.length() + suffix.length());
      if (!prefix.isEmpty() && !Character.isWhitespace(translation.charAt(0))) {
         result.append(prefix);
      }
      result.append(translation);
      if (!suffix.isEmpty() && !Character.isWhitespace(translation.charAt(translation.length() - 1))) {
         result.append(suffix);
      }
      return result.toString();
   }

   private static Style localizeStyle(Style style) {
      if (style == null) {
         return null;
      }
      HoverEvent hoverEvent = style.getHoverEvent();
      if (hoverEvent instanceof HoverEvent.ShowText showText) {
         Component originalHover = showText.value();
         Component localizedHover = localize(originalHover);
         if (localizedHover != originalHover) {
            return style.withHoverEvent(new HoverEvent.ShowText(localizedHover));
         }
      }
      return style;
   }

   public static Component localize(Component component) {
      if (component == null || ClientContext.languageTable == null) {
         return component;
      }
      ComponentContents contents = component.getContents();
      List<Component> siblings = component.getSiblings();
      Style originalStyle = component.getStyle();
      Style localizedStyle = localizeStyle(originalStyle);
      boolean styleChanged = localizedStyle != originalStyle;
      if (contents instanceof PlainTextContents plainText) {
         String original = plainText.text();
         String translated = tr(original);
         boolean unchanged = Objects.equals(original, translated);
         if (unchanged && siblings.isEmpty() && !styleChanged) {
            return component;
         }
         MutableComponent copy = Component.literal(unchanged ? original : translated);
         copy.setStyle(localizedStyle);
         for (Component sibling : siblings) {
            copy.append(localize(sibling));
         }
         return copy;
      }
      if (siblings.isEmpty() && !styleChanged) {
         return component;
      }
      MutableComponent copy = MutableComponent.create(contents);
      copy.setStyle(localizedStyle);
      for (Component sibling : siblings) {
         copy.append(localize(sibling));
      }
      return copy;
   }

   public static String displayName(String keyPrefix, String name) {
      if (name == null) {
         return "";
      }
      return translate(keyPrefix + name, name);
   }

   public static String displayValue(NamedEntry entry) {
      if (entry == null) {
         return "";
      }
      String name = entry.getName();
      return translate("names.values." + name, name);
   }

   private record TranslationTemplate(Pattern pattern, String translation) {
   }
}
