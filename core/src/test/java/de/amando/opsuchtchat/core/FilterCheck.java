package de.amando.opsuchtchat.core;

import de.amando.opsuchtchat.core.advert.AdvertTimer;
import de.amando.opsuchtchat.core.booster.BoosterTimes;
import de.amando.opsuchtchat.core.booster.BoosterType;
import de.amando.opsuchtchat.core.chat.TeleportButtons;
import de.amando.opsuchtchat.core.chat.ChatClearDetector;
import de.amando.opsuchtchat.core.chat.ChatText;
import de.amando.opsuchtchat.core.chat.LineFitter;
import de.amando.opsuchtchat.core.chat.ServerChangeGuard;
import de.amando.opsuchtchat.core.command.CommandSuggestionList;
import de.amando.opsuchtchat.core.command.WarpSuggestions;
import de.amando.opsuchtchat.core.input.ChatInput;
import de.amando.opsuchtchat.core.command.ServerSuggestions;
import de.amando.opsuchtchat.core.pass.PassTasks;
import de.amando.opsuchtchat.core.tab.RealNames;
import de.amando.opsuchtchat.core.tab.SkullMessages;
import de.amando.opsuchtchat.core.tab.SystemMessages;
import de.amando.opsuchtchat.core.tab.TabManager;
import de.amando.opsuchtchat.core.tab.TabTemplate;
import de.amando.opsuchtchat.core.tab.TeleportSent;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Checks every sample line against every tab template. Not part of the addon jar; run with
 * {@code gradlew :core:checkFilters}. Exits with code 1 if a line lands in the wrong templates.
 *
 * <p>The "Rest" column assumes the default tabs: OPSUCHT (Rest), MSG and CLAN.</p>
 */
public final class FilterCheck {

  private static final Set<TabTemplate> DEFAULT_SELECTIVE = EnumSet.of(TabTemplate.MSG, TabTemplate.CLAN);

  private static final Logger LOGGER = Logger.getLogger(FilterCheck.class.getName());

  private FilterCheck() {
  }

  public static void main(String[] args) {
    List<String> failures = new ArrayList<>();

    check(failures, "OPSUCHT » Willkommen auf OPSUCHT!",
        TabTemplate.SYSTEM);
    check(failures, "FREUNDE » [MaxMustermann12 -> Mir] na",
        TabTemplate.MSG);
    check(failures, "00:43:45 FREUNDE » [MaxMustermann12 -> Mir] na",
        TabTemplate.MSG);
    check(failures, "[00:43] FREUNDE » [Du -> drachenluck] Hey, kommst du auf cb1?",
        TabTemplate.MSG);
    check(failures, "FREUNDE » [~Nickname -> Mir] hi",
        TabTemplate.MSG);
    check(failures, "FREUNDE » drachenluck spielt nun auf cb1!",
        TabTemplate.FRIENDS);
    check(failures, "@CLAN | (cb5) Co-Anführer Johnnyboy13372 » Hallo",
        TabTemplate.CLAN);
    check(failures, "00:43:36 @CLAN | (cb5) Mitglied ~Nick » moin",
        TabTemplate.CLAN);
    check(failures, "Spieler | Steve » Verkaufe Diamanten",
        TabTemplate.PLAYER);
    check(failures, "Premium | ~Nick_123 » jemand cb1?",
        TabTemplate.PLAYER);
    check(failures, "OPSUCHT » Du wurdest überboten!",
        TabTemplate.SYSTEM, TabTemplate.AUCTION);
    check(failures, "OPSUCHT »\nDein Gebot von 500$ wurde abgegeben.",
        TabTemplate.SYSTEM, TabTemplate.AUCTION);
    check(failures, "\n FREUNDE »\n[drachenluck -> Mir] Zeile zwei",
        TabTemplate.MSG);
    check(failures, "Willkommen\nOPSUCHT » Zweite Zeile",
        TabTemplate.SYSTEM);
    check(failures, "Screenshot gespeichert als 2026-12-04_00.44.png");
    check(failures, "»\nPLATIN | MaxMustermann12 » hi\n»",
        TabTemplate.PLAYER);

    check(failures, "@CLAN | Anführer MaxMustermann12 » test",
        TabTemplate.CLAN);
    check(failures, "»\n@CLAN | Anführer MaxMustermann12 » test\n»",
        TabTemplate.CLAN);

    // The old main tab (template "All") must become "Rest", also with the colour stored with alpha.
    if (!TabManager.isOldDefaultMainTab("OPSUCHT", TabTemplate.ALL, 0xFFA855F7)
        || !TabManager.isOldDefaultMainTab("OPSUCHT", TabTemplate.ALL, 0xA855F7)
        || TabManager.isOldDefaultMainTab("OPSUCHT", TabTemplate.ALL, 0xFF22C55E)
        || TabManager.isOldDefaultMainTab("Alles", TabTemplate.ALL, 0xFFA855F7)) {
      failures.add("FAIL  migration of the old main tab to \"Rest\"");
    } else {
      LOGGER.info("ok    migration of the old main tab to \"Rest\"");
    }

    checkFrame(failures, "»\nPLATIN | MaxMustermann12 » hi\n»", "PLATIN | MaxMustermann12 » hi");
    checkFrame(failures, " » \n\nPLATIN | Steve » a\nb\n» ", "PLATIN | Steve » a\nb");
    checkFrame(failures, "OPSUCHT » Verbinde zu CB5...", "OPSUCHT » Verbinde zu CB5...");
    checkFrame(failures, "» \nPLATIN | ~Elvo » Ich suche Wither Roses!\n »​",
        "PLATIN | ~Elvo » Ich suche Wither Roses!");
    checkFrame(failures, "≫\nSpieler | Steve » hi\n> ", "Spieler | Steve » hi");
    checkFrame(failures, "»\nSpieler | Steve » a\n»\nb", "Spieler | Steve » a\n»\nb");
    checkValue(failures, "frame line with text", String.valueOf(ChatText.isFrameLine("» hi")),
        "false");
    checkFrame(failures, "»", "»");
    checkFrame(failures, "»\n»", "»\n»");
    // Team messages are normal player lines: only PLAYER matches, so the main tab shows them.
    check(failures, "Sup | Catack4u » @TiziQueen, bei /fischerei", TabTemplate.PLAYER);
    check(failures, "»\nSup | Catack4u » ja ich bin da\n»", TabTemplate.PLAYER);
    check(failures, "Mod | ~Nick » kein Spam bitte", TabTemplate.PLAYER);
    check(failures, "Admin | Chef » Auktion startet gleich", TabTemplate.PLAYER);
    check(failures, "Supreme | ~TexasKarotte213 » wer will geschenke", TabTemplate.PLAYER);
    checkValue(failures, "team message is no clear notice",
        String.valueOf(ChatText.isClearNotice("»\nSup | Catack4u » ich habe den Chat gelesen\n»")),
        "false");
    // Empty lines made of blank characters servers use (braille blank, Hangul filler).
    checkValue(failures, "braille blank is blank",
        String.valueOf(ChatText.isBlankText("⠀ ㅤ")), "true");
    checkValue(failures, "braille blank line is a frame line",
        String.valueOf(ChatText.isOnlyFrameLines("⠀")), "true");
    // Advert reminder: an interval after joining, then every interval until "/werbung".
    long minute = 60_000L;
    AdvertTimer advert = new AdvertTimer();
    StringBuilder reminders = new StringBuilder();
    advert.update(true, 0L, 15 * minute);
    for (long time = 0L; time <= 50 * minute; time += minute) {
      if (time == 20 * minute) {
        advert.advertSent(time, 15 * minute);
      }
      if (advert.update(true, time, 15 * minute)) {
        reminders.append(time / minute).append(' ');
      }
    }
    checkValue(failures, "advert reminders (minutes)", reminders.toString().trim(), "15 35 50");
    checkValue(failures, "advert off on other servers",
        String.valueOf(advert.update(false, 100 * minute, 15 * minute)), "false");
    checkValue(failures, "advert restarts after rejoin",
        advert.update(true, 101 * minute, 15 * minute) + " "
            + advert.update(true, 115 * minute, 15 * minute) + " "
            + advert.update(true, 116 * minute, 15 * minute), "false false true");
    checkValue(failures, "advert commands",
        AdvertTimer.isAdvertCommand("/werbung Kaufe Diamanten") + " "
            + AdvertTimer.isAdvertCommand("/Werbung") + " "
            + AdvertTimer.isAdvertCommand("/werbungen") + " "
            + AdvertTimer.isAdvertCommand("werbung"), "true true false false");
    // Frame lines are left out before wrapping; the time moves to the message, which is then
    // wrapped once as a whole: no line wider than the chat, no word on a line of its own.
    checkFrameWrap(failures, "frame wrap PLATIN",
        List.of("[17:14] »", "PLATIN | MaxMustermann12 » na willkommen im cb 5 :)", "»"), 34,
        "[17:14] PLATIN | MaxMustermann12 »|na willkommen im cb 5 :)");
    checkFrameWrap(failures, "frame wrap OP",
        List.of("[17:14] »", "OP | ~Black_Sheep » Guckt Gerne mal bei /ah .Radtynator", "»"), 40,
        "[17:14] OP | ~Black_Sheep » Guckt Gerne|mal bei /ah .Radtynator");
    List<String> noFrame = List.of("[19:55] PLATIN | MaxMustermann12 » wie geht euch alle so ?");
    checkValue(failures, "message without frame lines unchanged",
        String.valueOf(LineFitter.withoutFrameLines(noFrame, true, line -> line,
            (time, line) -> time + line) == noFrame), "true");
    // A lone "»" line around a team message is dropped as a whole, the team message stays.
    checkValue(failures, "only frame: »", String.valueOf(ChatText.isOnlyFrameLines("»")), "true");
    checkValue(failures, "only frame: » with spaces",
        String.valueOf(ChatText.isOnlyFrameLines("  » \n>> ")), "true");
    checkValue(failures, "only frame: team message",
        String.valueOf(ChatText.isOnlyFrameLines("»\nSup | Catack4u » bei /fischerei\n»")),
        "false");
    checkFrame(failures, "»\nSup | Catack4u » bei /fischerei\n»",
        "Sup | Catack4u » bei /fischerei");
    checkValue(failures, "log escapes invisible characters",
        ChatText.escapeForLog("Sup​ | Kä » hi\n"), "Sup\\u200B | Kä » hi\\n\\uE001");

    checkPartner(failures, "FREUNDE » [drachenluck -> Mir] hi", "drachenluck");
    checkPartner(failures, "FREUNDE » [Du -> drachenluck] hi", "drachenluck");
    checkPartner(failures, "FREUNDE » [~Nick_1 -> Mir] hi", "~Nick_1");
    checkPartner(failures, "FREUNDE » drachenluck spielt nun auf cb1!", null);
    checkPartner(failures, "FREUNDE » [OPSUCHT -> Mir] Psst... Wusstest du schon?", null);
    check(failures, "FREUNDE » [OPSUCHT -> Mir] Psst... Wusstest du schon? Mit Kristallen kannst "
        + "du bei uns Kisten kaufen! /warp kisten", TabTemplate.SYSTEM);
    check(failures, "FREUNDE » [opsucht -> Mir] Psst...", TabTemplate.SYSTEM);
    checkNames(failures, "FREUNDE » [OPSUCHT -> Mir] Psst...", "");

    // "/msg {last} " without a known player becomes "/msg ", and "Name text" is sent after it.
    checkValue(failures, "fill unknown", ChatText.fillPlaceholder("/msg {last} ", "{last}", null),
        "/msg ");
    checkValue(failures, "fill known",
        ChatText.fillPlaceholder("/msg {last} ", "{last}", "drachenluck"), "/msg drachenluck ");
    checkValue(failures, "fill without placeholder",
        ChatText.fillPlaceholder("@clan ", "{last}", null), "@clan ");
    checkValue(failures, "send unknown",
        ChatText.fillPlaceholder("/msg {last} ", "{last}", null) + "drachenluck hi",
        "/msg drachenluck hi");
    checkValue(failures, "name and message \"Steve hi\"",
        String.valueOf(ChatText.hasNameAndMessage("Steve hi")), "true");
    checkValue(failures, "name and message \"Steve\"",
        String.valueOf(ChatText.hasNameAndMessage("Steve")), "false");
    checkValue(failures, "name and message \"Steve \"",
        String.valueOf(ChatText.hasNameAndMessage("Steve ")), "false");
    checkValue(failures, "target /msg", ChatText.privateMessageTarget("/msg Steve hi"), "Steve");
    checkValue(failures, "target /W", ChatText.privateMessageTarget("/W Steve hi du"), "Steve");
    checkValue(failures, "target /tell", ChatText.privateMessageTarget("/tell Steve hi"), "Steve");
    checkValue(failures, "target /whisper",
        ChatText.privateMessageTarget("/whisper Steve hi"), "Steve");
    checkValue(failures, "target name only", ChatText.privateMessageTarget("/msg Steve"), null);
    checkValue(failures, "target /r", ChatText.privateMessageTarget("/r hi"), null);
    checkValue(failures, "target chat", ChatText.privateMessageTarget("hallo Steve"), null);

    // MSG tab: "/msg " without a player, the text starts with the name.
    checkValue(failures, "MSG default prefix", TabTemplate.MSG.getDefaultSendPrefix(), "/msg ");
    checkValue(failures, "needs name /msg",
        String.valueOf(ChatText.isPrivateMessageCommandWithoutName("/msg ")), "true");
    checkValue(failures, "needs name /msg Steve",
        String.valueOf(ChatText.isPrivateMessageCommandWithoutName("/msg Steve ")), "false");
    checkValue(failures, "needs name @clan",
        String.valueOf(ChatText.isPrivateMessageCommandWithoutName("@clan ")), "false");
    // Server messages switched off: hidden, except answers to own commands and server tabs.
    String shop = "OPSUCHT » Du willst den Server unterstützen? Schau mal in unserem Shop vorbei!";
    checkValue(failures, "system off hides server message",
        SystemMessages.hides(false, true, TabTemplate.REST, shop, false) + " "
            + SystemMessages.hides(false, true, TabTemplate.ALL, "OPSUCHT » ➜ shop.opsucht.net", false),
        "true true");
    checkValue(failures, "system on shows server message",
        String.valueOf(SystemMessages.hides(true, true, TabTemplate.REST, shop, false)), "false");
    checkValue(failures, "system off keeps answers and server tabs",
        SystemMessages.hides(false, true, TabTemplate.REST, "OPSUCHT » Diesen Befehl gibt es nicht!", true)
            + " " + SystemMessages.hides(false, true, TabTemplate.SYSTEM, shop, false) + " "
            + SystemMessages.hides(false, true, TabTemplate.AUCTION, shop, false),
        "false false false");
    checkValue(failures, "system off keeps players and friends",
        SystemMessages.hides(false, true, TabTemplate.REST, "Spieler | FinnGurke_ » sammel mal ein", false)
            + " " + SystemMessages.hides(false, true, TabTemplate.MSG, "FREUNDE » [Luca -> Mir] hi", false)
            + " " + SystemMessages.hides(false, true, TabTemplate.MSG,
            "OPSUCHT Chat » Du kannst wieder Werbung machen!", false),
        "false false false");
    checkValue(failures, "own reply window",
        SystemMessages.isOwnReply(10_000L, 8_000L) + " " + SystemMessages.isOwnReply(12_000L, 8_000L)
            + " " + SystemMessages.isOwnReply(10_000L, 0L),
        "true false false");
    // /skull: target, head messages and the server's answer within 10 s.
    checkValue(failures, "skull target",
        SkullMessages.target("/skull .Steep133") + "|" + SkullMessages.target("/skull") + "|"
            + SkullMessages.target("/msg x hi"),
        ".Steep133||null");
    checkValue(failures, "skull messages",
        SkullMessages.isHeadMessage("OPSUCHT » Du hast den Kopf von .Steep133 erhalten.") + " "
            + SkullMessages.isHeadMessage("OPSUCHT » Du hast 5$ erhalten.") + " "
            + SkullMessages.isAnswer("OPSUCHT » Der Spieler Steep133 ist offline.", 15_000L,
            8_000L, ".Steep133") + " "
            + SkullMessages.isAnswer("OPSUCHT » Kopf erhalten.", 19_000L, 8_000L, "") + " "
            + SkullMessages.isAnswer("Luca | Spieler » Steep133 ist cool", 9_000L, 8_000L,
            ".Steep133"),
        "true false true false false");
    // Own /tpa: target and the server's answer within 10 s.
    checkValue(failures, "teleport sent",
        TeleportSent.target("/tpa .Steep133") + "|" + TeleportSent.target("/tpahere Luca") + "|"
            + TeleportSent.target("/tpa") + "|" + TeleportSent.target("/tpaccept") + " "
            + TeleportSent.isAnswer("OPSUCHT » Du hast .Steep133 eine Teleportanfrage gesendet.",
            17_000L, 8_000L, ".Steep133") + " "
            + TeleportSent.isAnswer("TPA » Anfrage an Steep133 verschickt", 9_000L, 8_000L,
            ".Steep133") + " "
            + TeleportSent.isAnswer("OPSUCHT » Teleportanfrage gesendet.", 19_000L, 8_000L,
            "Luca") + " "
            + TeleportSent.isAnswer("FREUNDE » [Luca -> Mir] tpa mal", 9_000L, 8_000L, "Luca")
            + " " + TeleportSent.isAnswer("OPSUCHT » Bitte warte eine Sekunde, bevor du einen "
            + "weiteren Command ausführen kannst!", 8_500L, 8_000L, ".Steep133"),
        ".Steep133|Luca|null|null true true false false true");
    // Money messages (e.g. the result of /sell) follow their own switch.
    String sold = "OPSUCHT » Du hast 64 Items für 1.234,50$ verkauft.";
    checkValue(failures, "money message detected",
        SystemMessages.isMoneyMessage(sold) + " "
            + SystemMessages.isMoneyMessage("OPSUCHT » Du hast 5.000$ von Luca erhalten.") + " "
            + SystemMessages.isMoneyMessage(shop) + " "
            + SystemMessages.isMoneyMessage("Spieler | Luca » verkaufe Elytra für 5k$"),
        "true true false false");
    checkValue(failures, "money on: shown even with system off",
        String.valueOf(SystemMessages.hides(false, true, TabTemplate.REST, sold, false)), "false");
    checkValue(failures, "money off: hidden even with system on",
        SystemMessages.hides(true, false, TabTemplate.REST, sold, false) + " "
            + SystemMessages.hides(true, false, TabTemplate.REST, sold, true) + " "
            + SystemMessages.hides(true, false, TabTemplate.REST, shop, false),
        "true true false");
    checkValue(failures, "friend requests",
        SystemMessages.isFriendRequest(
            "FREUNDE » Du hast 1 offene Freundschafts-Anfrage. Akzeptiere diese mit /freund") + " "
            + SystemMessages.isFriendRequest(
            "FREUNDE » Luca hat dir eine Freundschaftsanfrage gesendet\n[Annehmen] [Ablehnen]") + " "
            + SystemMessages.isFriendRequest("FREUNDE » Luca spielt nun auf cb1!") + " "
            + SystemMessages.isFriendRequest("FREUNDE » [Luca -> Mir] Anfrage?") + " "
            + SystemMessages.isFriendRequest("Spieler | Luca » Freundschaftsanfrage bitte"),
        "true true false false false");
    checkValue(failures, "teleport requests",
        SystemMessages.isTeleportRequest("OPSUCHT » Luca möchte sich zu dir teleportieren.\n"
            + "[Annehmen] [Ablehnen]") + " "
            + SystemMessages.isTeleportRequest("OPSUCHT » Luca möchte, dass du dich zu ihm "
            + "teleportierst. /tpaccept") + " "
            + SystemMessages.isTeleportRequest("OPSUCHT » Schon deine täglichen Belohnungen "
            + "abgeholt?") + " "
            + SystemMessages.isTeleportRequest("Spieler | Luca » mach mal tpa zu mir") + " "
            + SystemMessages.isTeleportRequest("FREUNDE » [Luca -> Mir] tpa?"),
        "true true false false false");
    checkValue(failures, "real names",
        realName("OPSUCHT » Der echte Name von ~daBinne ist Bine_123.") + " "
            + realName("~daBinne ist Bine_123") + " "
            + realName("OPSUCHT » Bine_123 ist als ~daBinne genickt.") + " "
            + realName("OPSUCHT » Der Spieler ~daBinne ist nicht genickt.") + " "
            + realName("OPSUCHT » Willkommen auf CB5!") + " "
            + RealNames.askedNick("/realname ~daBinne") + " " + RealNames.askedNick("/msg Luca")
            + " " + RealNames.lastName("/rn ~daBinne"),
        "Bine_123 Bine_123 Bine_123 null null daBinne null daBinne");
    String servers = "Cb1,Cb2,Cb3,Cb4,Cb5,Cb6";
    checkValue(failures, "navigator server names",
        ServerSuggestions.suggest("/navigator ", 11, servers).texts() + " "
            + ServerSuggestions.suggest("/navigator c", 12, servers).texts().size() + " "
            + ServerSuggestions.suggest("/NAVIGATOR cb3", 14, servers).texts() + " "
            + ServerSuggestions.suggest("/navigator cb7", 14, servers) + " "
            + ServerSuggestions.suggest("/warp cb", 8, servers) + " "
            + ServerSuggestions.suggest("/navigator cb", 5, servers),
        "[Cb1, Cb2, Cb3, Cb4, Cb5, Cb6] 6 [Cb3] null null null");
    checkValue(failures, "pass tasks", passTasks(), "[] [] [Spawner abbauen] [] "
        + "[Eiswanderer töten] [] [Fichtenholz abbauen] [Spawner abbauen] [Kalzit abbauen] [] "
        + "[][Spawner abbauen] []");
    checkValue(failures, "pass task counts",
        PassTasks.parse("Fichtenstamm abbauen - 3.000 verbleibend").remaining() + " "
            + PassTasks.parse("Kalzit abbauen - 1.234 verbleibend").remaining() + " "
            + PassTasks.parse("Spawner abbauen - 3 verbleibend").name() + " "
            + PassTasks.parse("Willkommen auf OPSUCHT"),
        "3000 1234 Spawner abbauen null");
    checkValue(failures, "pass task server notes",
        SystemMessages.isPassTaskDone("OPSUCHT » Du hast die Aufgabe Fichtenstamm abbauen "
            + "abgeschlossen!") + " "
            + SystemMessages.isPassTaskDone("OPSUCHT » Du hast 150 XP erhalten.") + " "
            + SystemMessages.isPassTaskDone("OPSUCHT » Du hast 500$ erhalten.") + " "
            + SystemMessages.isPassTaskDone("Spieler | Luca » Aufgabe geschafft"),
        "true true false false");
    checkValue(failures, "team announcement frames",
        SystemMessages.isAnnouncementFrame("x                    x INFO x                    x")
            + " " + SystemMessages.isAnnouncementFrame("x────────x INFO x────────x")
            + " " + SystemMessages.isAnnouncementFrame("✖━━━━━ ACHTUNG ━━━━━✖")
            + " " + SystemMessages.isAnnouncementFrame("INFO")
            + " " + SystemMessages.isAnnouncementFrame("OPSUCHT » INFO: Server startet neu")
            + " " + SystemMessages.isAnnouncementFrame("Spieler | Luca » info")
            + " " + SystemMessages.isAnnouncementFrame("x────────x")
            + " " + SystemMessages.isAnnouncementFrame("INFO\nDer Server startet neu"),
        "true true true true false false false false");
    checkValue(failures, "server change keeps the chat", serverChangeGuard(),
        "-1 -1 -1 50000 -1 -1");
    checkValue(failures, "empty-line clears and server changes", blankClears(),
        "joined:kept midgame:cleared joined+notice:cleared late:cleared before:kept");
    checkValue(failures, "booster times", boosterTimes(),
        "2026-12-14T00:12 2027-01-02T10:00 266400000 4:ByteException_ 2026-12-14T00:12 true"
            + " jobTreasure,4," + BOOSTER_END + ",ByteException_ false false");
    checkValue(failures, "teleport buttons", String.join(" | ",
        String.valueOf(TeleportButtons.requester(
            "OPSUCHT » Klicke, um die Anfrage von Pumapfote123 anzunehmen")),
        String.valueOf(TeleportButtons.requester("OPSUCHT » Pumapfote123 möchte sich zu dir"
            + " teleportieren!")),
        TeleportButtons.denyCommand("/tpaccept Pumapfote123", "Pumapfote123"),
        TeleportButtons.denyCommand("/tpa accept Pumapfote123", "Pumapfote123"),
        TeleportButtons.denyCommand("/tpyes", "Pumapfote123")),
        "Pumapfote123 | null | /tpdeny Pumapfote123 | /tpa deny Pumapfote123 | /tpdeny Pumapfote123");
    checkValue(failures, "real names expire",
        String.valueOf(expiredRealName()), "null");
    checkValue(failures, "teleport requests 2",
        SystemMessages.isTeleportRequest("TPA » Luca hat dir eine Teleportationsanfrage "
            + "gesendet.") + " "
            + SystemMessages.isTeleportRequest("[Annehmen] [Ablehnen]", "/tpaccept Luca\n/tpdeny Luca")
            + " "
            + SystemMessages.isTeleportRequest("OPSUCHT » Du möchtest dich zu einem Spieler "
            + "teleportieren?\n➜ /tpa <name>") + " "
            + SystemMessages.isTeleportRequest("OPSUCHT » Du wurdest teleportiert.") + " "
            + SystemMessages.isTeleportRequest("OPSUCHT » Klicke hier", "/warp spawn"),
        "true true false true false");
    checkValue(failures, "teleport requests 3",
        SystemMessages.isTeleportRequest("OPSUCHT » Pumapfote123 hat dir eine Anfrage gesendet",
            "/tpaaccept Pumapfote123") + " "
            + SystemMessages.isTeleportRequest("[ANNEHMEN] [ABLEHNEN]", "/tpadeny Luca") + " "
            + SystemMessages.isTeleportRequest("OPSUCHT » Pumapfote123 wurde zu dir teleportiert.")
            + " " + SystemMessages.isTeleportRequest("OPSUCHT » Luca hat dir eine TPA geschickt")
            + " " + SystemMessages.isTeleportRequest("OPSUCHT » Luca möchte, dass du dich zu ihm "
            + "teleportierst") + " "
            + SystemMessages.isTeleportRequest("[Annehmen]", "/tpy Luca") + " "
            + SystemMessages.isTeleportRequest("OPSUCHT » ➜ /tpa <name>", "/tpa ") + " "
            + SystemMessages.isServerLine("[Annehmen] [Ablehnen]") + " "
            + SystemMessages.isServerLine("Spieler | Luca » [Annehmen]"),
        "true true true true true true false true false");
    checkValue(failures, "reply command /r",
        ChatText.isReplyCommand("/r") + " " + ChatText.isReplyCommand("/r ") + " "
            + ChatText.isReplyCommand("/R hallo") + " " + ChatText.isReplyCommand("/rang") + " "
            + ChatText.isReplyCommand("/msg Luca hi") + " " + ChatText.isReplyCommand("r hi"),
        "true true true false false false");
    checkValue(failures, "needs name (command typed)",
        String.valueOf(ChatText.isPrivateMessageCommandWithoutName("")), "false");

    // Click on a private message puts the player in front.
    checkValue(failures, "click empty", ChatText.replaceRecipient("Alex ", "", false), "Alex ");
    checkValue(failures, "click replaces name",
        ChatText.replaceRecipient("Alex ", "Steve hi du", false), "Alex hi du");
    checkValue(failures, "click replaces partial name",
        ChatText.replaceRecipient("Alex ", "Ste", false), "Alex ");
    checkValue(failures, "click after /r", ChatText.replaceRecipient("Alex ", "/r hi", false),
        "Alex hi");
    checkValue(failures, "click other tab",
        ChatText.replaceRecipient("/msg Alex ", "hallo", true), "/msg Alex hallo");
    checkValue(failures, "click other tab /msg",
        ChatText.replaceRecipient("/msg Alex ", "/msg Steve hallo", true), "/msg Alex hallo");

    // Chat clear by a team member: everything before must be forgotten.
    ChatClearDetector detector = new ChatClearDetector();
    String lastResult = "";
    for (int i = 0; i < 50; i++) {
      ChatClearDetector.Result result = detector.check("", 1000L + i);
      if (result != ChatClearDetector.Result.DROP) {
        lastResult += i + ":" + result + " ";
      }
    }
    checkValue(failures, "50 empty lines clear once", lastResult.strip(), "19:CLEAR_AND_DROP");
    checkValue(failures, "notice after empty lines",
        String.valueOf(detector.check("OPSUCHT » Der Chat wurde geleert", 1100L)),
        "CLEAR_AND_KEEP");
    checkValue(failures, "one message with 100 empty lines",
        String.valueOf(new ChatClearDetector().check("\n".repeat(100), 0L)), "CLEAR_AND_DROP");
    checkValue(failures, "empty lines then text in one message",
        String.valueOf(new ChatClearDetector().check("\n".repeat(30) + "Chat geleert von X", 0L)),
        "CLEAR_AND_KEEP");
    checkValue(failures, "slow empty lines do not clear",
        String.valueOf(slowBlankLines()), "false");
    checkValue(failures, "few empty lines",
        String.valueOf(new ChatClearDetector().check("\n\n", 0L)), "DROP");
    checkClearNotice(failures, "OPSUCHT » Der Chat wurde von Catack4u geleert.", true);
    checkClearNotice(failures, "Der Chat wurde gecleart!", true);
    checkClearNotice(failures, "[Team] Steve hat den Chat geleert", true);
    checkClearNotice(failures, "The chat has been cleared by an admin", true);
    checkClearNotice(failures, "Spieler | Steve » der chat wurde geleert lol", false);
    checkClearNotice(failures, "FREUNDE » [Steve -> Mir] Chat wurde geleert", false);
    checkClearNotice(failures, "OPSUCHT » Kennst du schon das Marktsystem?", false);

    // Player names for the tab completion.
    checkNames(failures, "Spieler | chaftLeon » mehr habe ich nicht", "chaftLeon");
    checkNames(failures, "@CLAN | (cb5) Anführer MaxMustermann12 » test", "MaxMustermann12");
    checkNames(failures, "Supreme | ~TexasKarotte213 » loite", "");
    checkNames(failures, "FREUNDE » Johnnyboy13372 spielt nun auf cb5!", "Johnnyboy13372");
    checkNames(failures, "FREUNDE » [drachenluck -> Mir] hi", "drachenluck");
    checkNames(failures, "OPSUCHT » dr_agonfly hat uns mit einem /vote unterstützt",
        "dr_agonfly");
    checkNames(failures, "OPSUCHT » Kennst du schon das Marktsystem?", "");
    checkValue(failures, "tab list name", ChatText.lastPlayerName("Spieler | Steve_12"),
        "Steve_12");

    // Tab: first match, more Tab presses go through all matches, Shift+Tab back.
    List<String> names = List.of("Johnnyboy13372", "johann", "Steve", "JohnDoe");
    ChatInput input = new ChatInput("John", List.of());
    input.complete(List.of(), names, false);
    checkValue(failures, "tab 1", input.text(), "JohnDoe");
    input.complete(List.of(), names, false);
    checkValue(failures, "tab 2", input.text(), "Johnnyboy13372");
    input.complete(List.of(), names, false);
    checkValue(failures, "tab 3 (wraps)", input.text(), "JohnDoe");
    input.complete(List.of(), names, true);
    checkValue(failures, "shift+tab", input.text(), "Johnnyboy13372");
    checkValue(failures, "tab list size", String.valueOf(input.suggestions().size()), "2");
    input.insert(" ");
    checkValue(failures, "typing closes the list", String.valueOf(input.suggestions().size()),
        "0");
    ChatInput sentence = new ChatInput("hallo st", List.of());
    sentence.complete(List.of(), names, false);
    checkValue(failures, "tab in a sentence", sentence.text(), "hallo Steve");

    // "/" opens the command list by itself; typing narrows it, nothing is picked or changed.
    List<String> commands = List.of("warp", "warps", "spawn", "msg", "tpa", "w");
    ChatInput command = new ChatInput("", List.of());
    command.setCommandSource(() -> commands);
    checkValue(failures, "empty: no command list", String.valueOf(command.suggestions().size()),
        "0");
    command.insert("/");
    checkValue(failures, "/ lists all commands", String.join(",", command.suggestions()),
        "/msg,/spawn,/tpa,/w,/warp,/warps");
    checkValue(failures, "/ picks nothing", String.valueOf(command.hasPickedCommand()), "false");
    command.insert("wa");
    checkValue(failures, "/wa narrows", String.join(",", command.suggestions()), "/warp,/warps");
    checkValue(failures, "/wa text unchanged", command.text(), "/wa");
    command.moveSuggestion(1);
    checkValue(failures, "arrow down picks first", command.text(), "/warp");
    command.complete(commands, List.of(), false);
    checkValue(failures, "tab picks next", command.text(), "/warps");
    checkValue(failures, "picked", String.valueOf(command.hasPickedCommand()), "true");
    command.acceptPicked();
    checkValue(failures, "enter takes it", command.text() + " " + command.suggestions().size(),
        "/warps 0");
    command.insert(" ");
    checkValue(failures, "space: no command list", String.valueOf(command.suggestions().size()),
        "0");
    command.setText("/warps");
    checkValue(failures, "exact single match: no list", String.valueOf(command.suggestions().size()),
        "0");
    command.setText("/x");
    checkValue(failures, "no match: no list", String.valueOf(command.suggestions().size()), "0");
    command.setText("hallo");
    checkValue(failures, "no slash: no list", String.valueOf(command.suggestions().size()), "0");
    command.setText("/");
    command.moveSuggestion(-1);
    checkValue(failures, "arrow up starts at the first", command.text(), "/msg");
    command.clearSuggestions();
    checkValue(failures, "esc closes", command.suggestions().size() + " " + command.text(),
        "0 /msg");
    ChatInput historyInput = new ChatInput("", List.of("/warp"));
    historyInput.setCommandSource(() -> commands);
    historyInput.browseHistory(-1);
    checkValue(failures, "history does not open the list",
        historyInput.text() + " " + historyInput.suggestions().size(), "/warp 0");
    ChatInput many = new ChatInput("", List.of());
    List<String> manyCommands = new ArrayList<>();
    for (int i = 10; i < 40; i++) {
      manyCommands.add("cmd" + i);
    }
    many.setCommandSource(() -> manyCommands);
    many.insert("/");
    many.moveSuggestion(-1);
    many.moveSuggestion(-1);
    checkValue(failures, "scroll follows the pick", String.valueOf(many.suggestionScroll()),
        String.valueOf(30 - ChatInput.VISIBLE_SUGGESTIONS));
    // Suggestions from Minecraft's command tree replace only their part of the text.
    ChatInput server = new ChatInput("", List.of("/warp"));
    int[] edits = {0};
    server.setEditListener(() -> edits[0]++);
    server.insert("/warp ");
    checkValue(failures, "edit asks for suggestions", String.valueOf(edits[0]), "1");
    server.showCommandSuggestions(6, 6, List.of("shop", "spawn"));
    checkValue(failures, "argument list", String.join(",", server.suggestions()) + " "
        + server.hasPickedCommand() + " " + server.text(), "shop,spawn false /warp ");
    server.moveSuggestion(1);
    checkValue(failures, "argument picked", server.text(), "/warp shop");
    server.complete(List.of(), List.of(), false);
    checkValue(failures, "argument tab", server.text(), "/warp spawn");
    server.acceptPicked();
    server.browseHistory(-1);
    checkValue(failures, "history asks for nothing", edits[0] + " " + server.text(), "1 /warp");
    server.showCommandSuggestions(1, 5, List.of("warp"));
    checkValue(failures, "only the typed command: no list",
        String.valueOf(server.suggestions().size()), "0");
    server.showCommandSuggestions(3, 9, List.of("x"));
    checkValue(failures, "range outside the text: no list",
        String.valueOf(server.suggestions().size()), "0");
    // Warp names from the settings after "/warp ", joined with the server's suggestions.
    checkValue(failures, "warps after /warp ",
        describe(WarpSuggestions.suggest("/warp ", 6, "spot, Farm;  nether")),
        "6-6 spot,Farm,nether");
    checkValue(failures, "warps filtered",
        describe(WarpSuggestions.suggest("/WARP f", 7, "spot,Farm")), "6-7 Farm");
    checkValue(failures, "no warps without the space",
        describe(WarpSuggestions.suggest("/warp", 5, "spot")), "null");
    checkValue(failures, "no warps for a second word",
        describe(WarpSuggestions.suggest("/warp spot x", 12, "spot")), "null");
    checkValue(failures, "no warps for /warps",
        describe(WarpSuggestions.suggest("/warps ", 7, "spot")), "null");
    checkValue(failures, "no warps when nothing fits",
        describe(WarpSuggestions.suggest("/warp x", 7, "spot")), "null");
    CommandSuggestionList fromServer =
        new CommandSuggestionList(6, 6, List.of("Spawn", "spot", "shop"));
    checkValue(failures, "warps joined without doubles",
        describe(WarpSuggestions.merge(fromServer,
            WarpSuggestions.suggest("/warp ", 6, "SPOT,arena"))),
        "6-6 arena,shop,Spawn,spot");
    checkValue(failures, "server suggests nothing: configured warps",
        describe(WarpSuggestions.merge(new CommandSuggestionList(6, 6, List.of()),
            WarpSuggestions.suggest("/warp ", 6, "spot"))), "6-6 spot");
    checkValue(failures, "server answer for another part wins",
        describe(WarpSuggestions.merge(new CommandSuggestionList(1, 6, List.of("warp")),
            WarpSuggestions.suggest("/warp ", 6, "spot"))), "1-6 warp");
    // A tab with the send prefix "/msg " asks for "/msg Joh" and shows the names for "Joh".
    CommandSuggestionList msgNames =
        new CommandSuggestionList(5, 8, List.of("Johnnyboy13372", "John_234"));
    checkValue(failures, "suggestions moved behind the send prefix",
        describe(msgNames.withoutPrefix(5)), "0-3 Johnnyboy13372,John_234");
    checkValue(failures, "suggestions for the prefix itself are dropped",
        describe(new CommandSuggestionList(1, 4, List.of("msg")).withoutPrefix(5)), "null");
    checkValue(failures, "no prefix: suggestions unchanged",
        describe(msgNames.withoutPrefix(0)), "5-8 Johnnyboy13372,John_234");
    many.scrollSuggestions(-100);
    checkValue(failures, "scroll clamps at top", String.valueOf(many.suggestionScroll()), "0");

    for (String failure : failures) {
      LOGGER.severe(failure);
    }
    if (!failures.isEmpty()) {
      LOGGER.severe(failures.size() + " filter check(s) failed");
      System.exit(1);
    }
    LOGGER.info("All filter checks passed");
  }

  /**
   * Checks that the empty "»" frame lines are cut off the way the chat listener does it.
   */
  private static void checkFrame(List<String> failures, String text, String expected) {
    int suffixStart = ChatText.emptyFrameSuffixStart(text);
    int prefixLength = ChatText.emptyFramePrefixLength(text);
    String actual = prefixLength < suffixStart ? text.substring(prefixLength, suffixStart) : text;
    String line = text.replace("\n", "\\n");
    if (actual.equals(expected)) {
      LOGGER.info("ok    frame " + line);
    } else {
      failures.add("FAIL  frame " + line + " -> " + actual.replace("\n", "\\n"));
    }
  }

  private static boolean slowBlankLines() {
    ChatClearDetector detector = new ChatClearDetector();
    for (int i = 0; i < 50; i++) {
      if (detector.check("", i * 3000L) != ChatClearDetector.Result.DROP) {
        return true;
      }
    }
    return false;
  }

  private static void checkClearNotice(List<String> failures, String text, boolean expected) {
    checkValue(failures, "clear notice " + text, String.valueOf(ChatText.isClearNotice(text)),
        String.valueOf(expected));
  }

  private static void checkNames(List<String> failures, String text, String expected) {
    List<String> found = new ArrayList<>();
    ChatText.collectPlayerNames(ChatText.matchText(text), found);
    checkValue(failures, "names " + text, String.join(",", found), expected);
  }

  private static String describe(CommandSuggestionList suggestions) {
    return suggestions == null
        ? "null"
        : suggestions.start() + "-" + suggestions.end() + " " + String.join(",", suggestions.texts());
  }

  /**
   * Leaves out the frame lines of a message's own lines, joins the rest and wraps it like the
   * chat does (one character is one pixel), then checks the lines and their width.
   */
  private static void checkFrameWrap(List<String> failures, String name, List<String> ownLines,
      int width, String expected) {
    List<String> kept = LineFitter.withoutFrameLines(ownLines, true, line -> line,
        (time, line) -> time + line);
    List<String> wrapped = new ArrayList<>();
    for (String own : kept) {
      String rest = own;
      while (rest.length() > width) {
        int cut = rest.lastIndexOf(' ', width);
        wrapped.add(rest.substring(0, cut));
        rest = rest.substring(cut + 1);
      }
      wrapped.add(rest);
    }
    checkValue(failures, name, String.join("|", wrapped), expected);
    for (String line : wrapped) {
      if (line.length() > width) {
        failures.add(name + ": line wider than the chat: " + line);
      }
    }
  }

  private static String realName(String answer) {
    RealNames names = new RealNames();
    names.expect("~daBinne", 1000L);
    names.learn(answer, 2000L);
    return names.realName("dabinne");
  }

  /**
   * Pass tasks: new bars are never reported, a count reaching 0 is, a nearly done bar that goes
   * away is, all bars going away at once (world change) is not.
   */
  private static String passTasks() {
    PassTasks tasks = new PassTasks();
    List<String> out = new ArrayList<>();
    out.add(tasks.update(List.of("Spawner abbauen - 3 verbleibend",
        "Eiswanderer töten - 40 verbleibend", "Kalzit abbauen - 1.859 verbleibend",
        "Willkommen auf OPSUCHT"), 1000L).toString());
    out.add(tasks.update(List.of("Spawner abbauen - 1 verbleibend",
        "Eiswanderer töten - 2 verbleibend", "Kalzit abbauen - 1.858 verbleibend"), 2000L)
        .toString());
    out.add(tasks.update(List.of("Spawner abbauen - 0 verbleibend",
        "Eiswanderer töten - 1 verbleibend", "Kalzit abbauen - 1.858 verbleibend"), 3000L)
        .toString());
    out.add(tasks.update(List.of("Spawner abbauen - 0 verbleibend",
        "Eiswanderer töten - 1 verbleibend", "Kalzit abbauen - 1.858 verbleibend"), 4000L)
        .toString());
    // Eiswanderer bar goes away right after the count went down: done.
    out.add(tasks.update(List.of("Spawner abbauen - 0 verbleibend",
        "Kalzit abbauen - 1.858 verbleibend"), 5000L).toString());
    // World change: every bar goes away at once.
    out.add(tasks.update(List.of(), 6000L).toString());
    // Big task (3000 wood): the bar goes away at 40, which is nearly done for 3000.
    PassTasks big = new PassTasks();
    big.updateBars(List.of(bar("1", "Fichtenholz abbauen - 3.000 verbleibend", 0.0F),
        bar("2", "Kalzit abbauen - 859 verbleibend", 0.1F)), 1000L);
    big.updateBars(List.of(bar("1", "Fichtenholz abbauen - 40 verbleibend", 0.98F),
        bar("2", "Kalzit abbauen - 859 verbleibend", 0.1F)), 2000L);
    out.add(big.updateBars(List.of(bar("2", "Kalzit abbauen - 859 verbleibend", 0.1F)), 2100L)
        .toString());
    // The same bar shows the next task right after the last one was nearly done.
    PassTasks next = new PassTasks();
    next.updateBars(List.of(bar("1", "Spawner abbauen - 2 verbleibend", 0.9F)), 1000L);
    out.add(next.updateBars(List.of(bar("1", "Eiswanderer töten - 40 verbleibend", 0.0F)), 1100L)
        .toString());
    // The bar says it is done.
    PassTasks text = new PassTasks();
    text.updateBars(List.of(bar("1", "Kalzit abbauen - 859 verbleibend", 0.1F)), 1000L);
    out.add(text.updateBars(List.of(bar("1", "Kalzit abbauen abgeschlossen ✔", 1.0F)), 1100L)
        .toString());
    // Far from done, the bar goes away while others stay: not done.
    PassTasks away = new PassTasks();
    away.updateBars(List.of(bar("1", "Kalzit abbauen - 859 verbleibend", 0.1F),
        bar("2", "Spawner abbauen - 3 verbleibend", 0.5F)), 1000L);
    out.add(away.updateBars(List.of(bar("2", "Spawner abbauen - 3 verbleibend", 0.5F)), 1100L)
        .toString());
    // The server makes a new bar for every count: no false note, 0 still counts.
    PassTasks renewed = new PassTasks();
    renewed.updateBars(List.of(bar("a", "Spawner abbauen - 3 verbleibend", 0.5F),
        bar("x", "Kalzit abbauen - 859 verbleibend", 0.1F)), 1000L);
    String step = renewed.updateBars(List.of(bar("b", "Spawner abbauen - 2 verbleibend", 0.6F),
        bar("x", "Kalzit abbauen - 859 verbleibend", 0.1F)), 1100L).toString();
    out.add(step + renewed.updateBars(List.of(bar("c", "Spawner abbauen - 0 verbleibend", 1.0F),
        bar("x", "Kalzit abbauen - 859 verbleibend", 0.1F)), 1200L));
    PassTasks fresh = new PassTasks();
    fresh.update(List.of("A - 3 verbleibend", "B - 2 verbleibend"), 1000L);
    fresh.update(List.of("A - 2 verbleibend", "B - 1 verbleibend"), 2000L);
    out.add(fresh.update(List.of(), 3000L).toString());
    return String.join(" ", out);
  }

  /**
   * A clear right before or after a server change is skipped, one without a change is carried
   * out after the delay. The delay also counts game ticks, so a frozen game does not end it.
   */
  private static String serverChangeGuard() {
    ServerChangeGuard guard = new ServerChangeGuard();
    List<String> out = new ArrayList<>();
    // Clear at 10000, server change at 10500 (reconnect): skipped.
    guard.clearRequested(10000L);
    out.add(dueAfter(guard, 10100L, 2));
    guard.serverChanged(10500L);
    out.add(dueAfter(guard, 10100L + ServerChangeGuard.CLEAR_DELAY_MILLIS,
        ServerChangeGuard.CLEAR_DELAY_TICKS));
    // Server change first, clear after it: skipped too.
    guard.clearRequested(15000L);
    out.add(dueAfter(guard, 15100L + ServerChangeGuard.CLEAR_DELAY_MILLIS,
        ServerChangeGuard.CLEAR_DELAY_TICKS));
    // A clear long after the change (F3+D, a command): carried out.
    guard.clearRequested(50000L);
    out.add(dueAfter(guard, 50100L + ServerChangeGuard.CLEAR_DELAY_MILLIS,
        ServerChangeGuard.CLEAR_DELAY_TICKS));
    // Clear at 60000, then the game freezes for 8 s (no ticks) and reports the change after it.
    guard.clearRequested(60000L);
    out.add(dueAfter(guard, 68000L, 0));
    guard.serverChanged(68000L);
    out.add(dueAfter(guard, 68100L, ServerChangeGuard.CLEAR_DELAY_TICKS));
    return String.join(" ", out);
  }

  private static final java.time.ZoneId BERLIN = java.time.ZoneId.of("Europe/Berlin");
  private static final long BOOSTER_END = java.time.LocalDateTime.of(2026, 12, 14, 0, 12)
      .atZone(BERLIN).toInstant().toEpochMilli();

  /** The booster menu's status panes: end time, remaining time, level, storing, "Nicht aktiv". */
  private static String boosterTimes() {
    List<String> out = new ArrayList<>();
    long now = java.time.LocalDateTime.of(2026, 12, 10, 22, 0).atZone(BERLIN).toInstant()
        .toEpochMilli();
    out.add(time(BoosterTimes.parseExpiry("Läuft ab: 14.12. um 00:12 Uhr", now, BERLIN)));
    long newYear = java.time.LocalDateTime.of(2026, 12, 31, 10, 0).atZone(BERLIN).toInstant()
        .toEpochMilli();
    out.add(time(BoosterTimes.parseExpiry("Läuft ab: 02.01. um 10:00 Uhr", newYear, BERLIN)));
    out.add(String.valueOf(
        BoosterTimes.parseRemaining("Verbleibende Zeit: 3 Tage und 2 Stunden")));
    BoosterTimes times = new BoosterTimes();
    times.update(BoosterType.JOB_TREASURE, List.of("Booster aktiv", "Booster aktiv", "",
        "Aktive Stufe: 4", "", "Aktiviert von: ByteException_", "",
        "Verbleibende Zeit: 3 Tage und 2 Stunden", "Läuft ab: 14.12. um 00:12 Uhr", "",
        "Erhöht die Chance, beim Arbeiten", "einen Job-Schatz zu finden", "ABC-Kaufpreis: 8,13$"),
        now, BERLIN);
    BoosterTimes.Active active = times.get(BoosterType.JOB_TREASURE, now);
    out.add(active == null ? "null" : active.level() + ":" + active.activatedBy());
    out.add(active == null ? "null" : time(active.expiresAt()));
    out.add(String.valueOf(times.anyActive(now)));
    String stored = times.serialize();
    out.add(stored);
    BoosterTimes loaded = new BoosterTimes();
    loaded.load(stored, BOOSTER_END + 1L);
    out.add(String.valueOf(loaded.anyActive(BOOSTER_END + 1L)));
    times.update(BoosterType.JOB_TREASURE, List.of("Nicht aktiv", "Nicht aktiv",
        "ABC-Kaufpreis: 8,13$"), now, BERLIN);
    out.add(String.valueOf(times.anyActive(now)));
    return String.join(" ", out);
  }

  private static String time(long millis) {
    return java.time.Instant.ofEpochMilli(millis).atZone(BERLIN).toLocalDateTime().toString();
  }

  private static String dueAfter(ServerChangeGuard guard, long now, int ticks) {
    for (int i = 0; i < ticks; i++) {
      guard.tick();
    }
    return String.valueOf(guard.dueClear(now));
  }

  /**
   * The same decision as the chat listener: 25 empty lines clear the chat a moment later, except
   * around joining a server (before or after it); a clear notice always clears at once.
   */
  private static String blankClears() {
    List<String> out = new ArrayList<>();
    out.add("joined:" + blankRun(1000L, 1500L, "Willkommen auf Farmwelt 3"));
    out.add("midgame:" + blankRun(1000L, 60000L, "Hallo"));
    out.add("joined+notice:" + blankRun(1000L, 1500L, "Der Chat wurde von Mod geleert"));
    out.add("late:" + blankRun(1000L, 1000L + ServerChangeGuard.WINDOW_MILLIS + 1000L, "Hi"));
    out.add("before:" + blankRun(3000L, 1000L, "Willkommen auf Farmwelt 3"));
    return String.join(" ", out);
  }

  /**
   * Server change at {@code joinedAt}, 25 empty lines from {@code at}, then {@code text}; then
   * the game runs on until any waiting clear is due.
   */
  private static String blankRun(long joinedAt, long at, String text) {
    ServerChangeGuard guard = new ServerChangeGuard();
    ChatClearDetector detector = new ChatClearDetector();
    boolean cleared = false;
    boolean joined = false;
    for (int i = 0; i <= 25; i++) {
      String line = i < 25 ? " " : text;
      long now = at + i;
      if (!joined && now >= joinedAt) {
        guard.serverChanged(joinedAt);
        joined = true;
      }
      ChatClearDetector.Result result = detector.check(line, now);
      boolean clear = result == ChatClearDetector.Result.CLEAR_AND_DROP
          || result == ChatClearDetector.Result.CLEAR_AND_KEEP;
      if (clear && ChatText.isClearNotice(line)) {
        cleared = true;
      } else if (clear) {
        guard.clearRequested(now);
      }
    }
    long end = at + 25 + ServerChangeGuard.CLEAR_DELAY_MILLIS;
    for (long now = at + 50; now <= end + 50; now += 50L) {
      if (!joined && now >= joinedAt) {
        guard.serverChanged(joinedAt);
        joined = true;
      }
      guard.tick();
      if (guard.dueClear(now) > 0L) {
        cleared = true;
      }
    }
    return cleared ? "cleared" : "kept";
  }


  private static PassTasks.Bar bar(String id, String text, float progress) {
    return new PassTasks.Bar(id, text, progress);
  }

  private static String expiredRealName() {
    RealNames names = new RealNames();
    names.expect("daBinne", 1000L);
    names.learn("~daBinne ist Bine_123", 1000L + RealNames.ANSWER_MILLIS + 1L);
    return names.realName("daBinne");
  }

  private static void checkValue(
      List<String> failures, String name, String actual, String expected) {
    boolean ok = expected == null ? actual == null : expected.equals(actual);
    if (ok) {
      LOGGER.info("ok    " + name + " -> " + actual);
    } else {
      failures.add("FAIL  " + name + " -> " + actual + ", expected " + expected);
    }
  }

  private static void checkPartner(List<String> failures, String text, String expected) {
    String actual = ChatText.privateMessagePartner(ChatText.matchText(text));
    boolean ok = expected == null ? actual == null : expected.equals(actual);
    if (ok) {
      LOGGER.info("ok    partner " + text + " -> " + actual);
    } else {
      failures.add("FAIL  partner " + text + " -> " + actual + ", expected " + expected);
    }
  }

  /**
   * @param expected the selective templates the line must match; ALL always matches, REST matches
   *                 if none of the default selective tabs (MSG, CLAN) matches
   */
  private static void check(List<String> failures, String plainText, TabTemplate... expected) {
    String matchText = ChatText.matchText(plainText);
    Set<TabTemplate> expectedSet = EnumSet.of(TabTemplate.ALL, TabTemplate.REST);
    for (TabTemplate template : expected) {
      expectedSet.add(template);
      if (DEFAULT_SELECTIVE.contains(template)) {
        expectedSet.remove(TabTemplate.REST);
      }
    }

    Set<TabTemplate> actual = EnumSet.noneOf(TabTemplate.class);
    boolean claimed = false;
    for (TabTemplate template : TabTemplate.values()) {
      if (template == TabTemplate.REST || template == TabTemplate.CUSTOM) {
        continue;
      }
      if (template.matches(matchText)) {
        actual.add(template);
        claimed |= DEFAULT_SELECTIVE.contains(template);
      }
    }
    if (!claimed) {
      actual.add(TabTemplate.REST);
    }

    String line = plainText.replace("\n", "\\n");
    if (actual.equals(expectedSet)) {
      LOGGER.info("ok    " + line + " -> " + actual);
    } else {
      failures.add("FAIL  " + line + "\n      expected " + expectedSet + "\n      actual   " + actual);
    }
  }
}
