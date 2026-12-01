"""Single source of truth for app strings and their translations.

Run `python tools/i18n.py` to regenerate:
  - android/app/src/main/res/values*/strings.xml
  - ios/SimpleRepeatAlarm/Localizable.xcstrings

Format placeholders use Android syntax (%1$s, %1$d). Plurals use CLDR categories.
To add a string: add it to STRINGS (or PLURALS) with every language, then re-run.
"""
import json
import pathlib
from xml.sax.saxutils import escape

ROOT = pathlib.Path(__file__).resolve().parent.parent

# Language code -> Android values folder suffix.
LANGS = {"en": "", "es": "-es", "pt": "-pt", "de": "-de", "fr": "-fr", "ja": "-ja", "hi": "-hi", "id": "-in"}

S = {}  # key -> {lang: text}


def s(key, en, es, pt, de, fr, ja, hi, id_):
    S[key] = dict(en=en, es=es, pt=pt, de=de, fr=fr, ja=ja, hi=hi, id=id_)


# ---- Notifications / shared -------------------------------------------------------------
s("alarm", "Alarm", "Alarma", "Alarme", "Wecker", "Alarme", "アラーム", "अलार्म", "Alarm")
s("snooze", "Snooze", "Posponer", "Soneca", "Schlummern", "Répéter", "スヌーズ", "स्नूज़", "Tunda")
s("dismiss", "Dismiss", "Descartar", "Dispensar", "Beenden", "Arrêter", "停止", "बंद करें", "Matikan")
s("cancel_snooze", "Cancel snooze", "Cancelar posposición", "Cancelar soneca", "Schlummern abbrechen",
  "Annuler la répétition", "スヌーズを解除", "स्नूज़ रद्द करें", "Batalkan tunda")
s("snoozed_until", "Snoozed until %1$s", "Pospuesta hasta las %1$s", "Soneca até %1$s", "Schlummert bis %1$s",
  "Répétée jusqu'à %1$s", "%1$sまでスヌーズ中", "%1$s तक स्नूज़", "Ditunda hingga %1$s")
s("channel_ringing", "Ringing alarms", "Alarmas sonando", "Alarmes tocando", "Klingelnde Wecker",
  "Alarmes qui sonnent", "鳴動中のアラーム", "बज रहे अलार्म", "Alarm yang berbunyi")
s("channel_ringing_desc", "Shows the alarm while it rings", "Muestra la alarma mientras suena",
  "Mostra o alarme enquanto ele toca", "Zeigt den Wecker, während er klingelt",
  "Affiche l'alarme pendant qu'elle sonne", "アラームが鳴っている間に表示します",
  "अलार्म बजते समय उसे दिखाता है", "Menampilkan alarm saat berbunyi")
s("channel_ringing_quiet", "Ringing alarm (screen open)", "Alarma sonando (pantalla abierta)",
  "Alarme tocando (tela aberta)", "Klingelnder Wecker (Bildschirm offen)", "Alarme qui sonne (écran ouvert)",
  "鳴動中のアラーム（画面表示中）", "बज रहा अलार्म (स्क्रीन खुली)", "Alarm berbunyi (layar terbuka)")
s("channel_status", "Snoozed and missed alarms", "Alarmas pospuestas y perdidas", "Alarmes adiados e perdidos",
  "Pausierte und verpasste Wecker", "Alarmes répétées et manquées", "スヌーズ中・見逃したアラーム",
  "स्नूज़ किए और छूटे अलार्म", "Alarm yang ditunda dan terlewat")
s("cancel", "Cancel", "Cancelar", "Cancelar", "Abbrechen", "Annuler", "キャンセル", "रद्द करें", "Batal")
s("ok", "OK", "Aceptar", "OK", "OK", "OK", "OK", "ठीक है", "OK")
s("save", "Save", "Guardar", "Salvar", "Speichern", "Enregistrer", "保存", "सेव करें", "Simpan")
s("undo", "Undo", "Deshacer", "Desfazer", "Rückgängig", "Annuler", "元に戻す", "पहले जैसा करें", "Urungkan")
s("alarm_deleted", "Alarm deleted", "Alarma eliminada", "Alarme excluído", "Wecker gelöscht", "Alarme supprimée",
  "アラームを削除しました", "अलार्म मिटाया गया", "Alarm dihapus")

# ---- Schedule wording -------------------------------------------------------------------
s("days_once", "Once", "Una vez", "Uma vez", "Einmalig", "Une fois", "1回のみ", "एक बार", "Sekali")
s("days_every_day", "Every day", "Todos los días", "Todos os dias", "Täglich", "Tous les jours", "毎日", "हर दिन",
  "Setiap hari")
s("days_weekdays", "Weekdays", "Lunes a viernes", "Dias úteis", "Werktags", "En semaine", "平日", "कामकाजी दिन",
  "Hari kerja")
s("days_weekends", "Weekends", "Fines de semana", "Fins de semana", "Am Wochenende", "Le week-end", "週末",
  "सप्ताहांत", "Akhir pekan")
s("today", "Today", "Hoy", "Hoje", "Heute", "Aujourd'hui", "今日", "आज", "Hari ini")
s("tomorrow", "Tomorrow", "Mañana", "Amanhã", "Morgen", "Demain", "明日", "कल", "Besok")
s("list_separator", ", ", ", ", ", ", ", ", ", ", "、", ", ", ", ")
s("interval_min", "%1$d min", "%1$d min", "%1$d min", "%1$d Min.", "%1$d min", "%1$d分", "%1$d मिनट", "%1$d mnt")
s("interval_h_min", "%1$d h %2$d min", "%1$d h %2$d min", "%1$d h %2$d min", "%1$d Std. %2$d Min.",
  "%1$d h %2$d min", "%1$d時間%2$d分", "%1$d घंटे %2$d मिनट", "%1$d jam %2$d mnt")
# %2$s below is an "every ..." phrase: every_interval or every_hour.
s("schedule_interval", "%1$s · %2$s until %3$s", "%1$s · %2$s hasta las %3$s",
  "%1$s · %2$s até %3$s", "%1$s · %2$s bis %3$s", "%1$s · %2$s jusqu'à %3$s",
  "%1$s · %3$sまで%2$s", "%1$s · %3$s तक %2$s", "%1$s · %2$s hingga %3$s")
s("every_interval", "every %1$s", "cada %1$s", "a cada %1$s", "alle %1$s", "toutes les %1$s", "%1$sごと",
  "हर %1$s", "setiap %1$s")
s("every_hour", "every hour", "cada hora", "a cada hora", "jede Stunde", "toutes les heures", "1時間ごと",
  "हर घंटे", "setiap jam")
s("dur_days", "%1$d d", "%1$d d", "%1$d d", "%1$d T.", "%1$d j", "%1$d日", "%1$d दिन", "%1$d hr")
s("dur_hours", "%1$d h", "%1$d h", "%1$d h", "%1$d Std.", "%1$d h", "%1$d時間", "%1$d घंटे", "%1$d jam")
s("dur_minutes", "%1$d min", "%1$d min", "%1$d min", "%1$d Min.", "%1$d min", "%1$d分", "%1$d मिनट", "%1$d mnt")
s("dur_less_than_minute", "less than 1 min", "menos de 1 min", "menos de 1 min", "weniger als 1 Min.",
  "moins d'1 min", "1分未満", "1 मिनट से कम", "kurang dari 1 mnt")
s("join_two", "%1$s and %2$s", "%1$s y %2$s", "%1$s e %2$s", "%1$s und %2$s", "%1$s et %2$s", "%1$s%2$s",
  "%1$s और %2$s", "%1$s dan %2$s")
s("join_three", "%1$s, %2$s and %3$s", "%1$s, %2$s y %3$s", "%1$s, %2$s e %3$s", "%1$s, %2$s und %3$s",
  "%1$s, %2$s et %3$s", "%1$s%2$s%3$s", "%1$s, %2$s और %3$s", "%1$s, %2$s, dan %3$s")
s("alarm_set", "Alarm set for %1$s from now.", "La alarma sonará en %1$s.", "O alarme vai tocar em %1$s.",
  "Wecker klingelt in %1$s.", "L'alarme sonnera dans %1$s.", "アラームは%1$s後に鳴ります。",
  "अलार्म %1$s बाद बजेगा।", "Alarm akan berbunyi dalam %1$s.")
s("alarm_set_soon", "Alarm set for less than 1 minute from now.", "La alarma sonará en menos de 1 minuto.",
  "O alarme vai tocar em menos de 1 minuto.", "Wecker klingelt in weniger als 1 Minute.",
  "L'alarme sonnera dans moins d'une minute.", "アラームは1分以内に鳴ります。",
  "अलार्म 1 मिनट से भी कम समय में बजेगा।", "Alarm akan berbunyi dalam kurang dari 1 menit.")
s("desc_once", "Rings once at %1$s.", "Suena una vez a las %1$s.", "Toca uma vez às %1$s.",
  "Klingelt einmal um %1$s.", "Sonne une fois à %1$s.", "%1$sに1回鳴ります。", "%1$s पर एक बार बजेगा।",
  "Berbunyi sekali pukul %1$s.")
s("desc_days", "Rings at %1$s, %2$s.", "Suena a las %1$s, %2$s.", "Toca às %1$s, %2$s.", "Klingelt um %1$s, %2$s.",
  "Sonne à %1$s, %2$s.", "%2$s%1$sに鳴ります。", "%1$s पर बजेगा, %2$s।", "Berbunyi pukul %1$s, %2$s.")
s("desc_interval_once", "Rings at %1$s, then %2$s until %3$s, one day only.",
  "Suena a las %1$s, luego %2$s hasta las %3$s, solo un día.",
  "Toca às %1$s, depois %2$s até %3$s, só um dia.",
  "Klingelt um %1$s, dann %2$s bis %3$s, nur an einem Tag.",
  "Sonne à %1$s, puis %2$s jusqu'à %3$s, un seul jour.",
  "%1$sに鳴り、その後%3$sまで%2$sに鳴ります（1日のみ）。",
  "%1$s पर बजेगा, फिर %3$s तक %2$s में, सिर्फ़ एक दिन।",
  "Berbunyi pukul %1$s, lalu %2$s hingga %3$s, hanya satu hari.")
s("desc_interval_days", "Rings at %1$s, then %2$s until %3$s, %4$s.",
  "Suena a las %1$s, luego %2$s hasta las %3$s, %4$s.",
  "Toca às %1$s, depois %2$s até %3$s, %4$s.",
  "Klingelt um %1$s, dann %2$s bis %3$s, %4$s.",
  "Sonne à %1$s, puis %2$s jusqu'à %3$s, %4$s.",
  "%4$s%1$sに鳴り、その後%3$sまで%2$sに鳴ります。",
  "%1$s पर बजेगा, फिर %3$s तक %2$s में, %4$s।",
  "Berbunyi pukul %1$s, lalu %2$s hingga %3$s, %4$s.")
s("phrase_every_day", "every day", "todos los días", "todos os dias", "täglich", "tous les jours", "毎日",
  "हर दिन", "setiap hari")
s("phrase_weekdays", "on weekdays", "de lunes a viernes", "em dias úteis", "an Werktagen", "en semaine", "平日の",
  "कामकाजी दिनों पर", "pada hari kerja")
s("phrase_weekends", "on weekends", "los fines de semana", "nos fins de semana", "am Wochenende", "le week-end",
  "週末の", "सप्ताहांत पर", "pada akhir pekan")
s("phrase_days", "on %1$s", "los %1$s", "às %1$s", "%1$s", "le %1$s", "%1$sの", "%1$s को", "setiap %1$s")
s("seconds_short", "%1$d sec", "%1$d s", "%1$d s", "%1$d Sek.", "%1$d s", "%1$d秒", "%1$d सेकंड", "%1$d dtk")

# ---- Edit screen ------------------------------------------------------------------------
s("new_alarm", "New alarm", "Nueva alarma", "Novo alarme", "Neuer Wecker", "Nouvelle alarme", "新しいアラーム",
  "नया अलार्म", "Alarm baru")
s("edit_alarm", "Edit alarm", "Editar alarma", "Editar alarme", "Wecker bearbeiten", "Modifier l'alarme",
  "アラームを編集", "अलार्म बदलें", "Edit alarm")
s("next_in", "Next in %1$s", "Siguiente en %1$s", "Próximo em %1$s", "Nächster in %1$s", "Prochaine dans %1$s",
  "次は%1$s後", "अगला %1$s में", "Berikutnya dalam %1$s")
s("days", "Days", "Días", "Dias", "Tage", "Jours", "曜日", "दिन", "Hari")
s("no_days", "No days selected: rings once, then turns off.",
  "Ningún día seleccionado: suena una vez y se desactiva.",
  "Nenhum dia selecionado: toca uma vez e depois desliga.",
  "Keine Tage ausgewählt: klingelt einmal und schaltet sich dann aus.",
  "Aucun jour sélectionné : sonne une fois, puis se désactive.",
  "曜日が未選択：1回鳴ったあとオフになります。",
  "कोई दिन नहीं चुना: एक बार बजेगा, फिर बंद हो जाएगा।",
  "Tidak ada hari dipilih: berbunyi sekali, lalu nonaktif.")
s("ring_every", "Ring every", "Sonar cada", "Tocar a cada", "Klingeln alle", "Sonner toutes les", "繰り返し間隔",
  "हर इतने समय बजे", "Bunyi setiap")
s("off", "Off", "No", "Desligado", "Aus", "Désactivé", "オフ", "बंद", "Nonaktif")
s("until", "Until", "Hasta", "Até", "Bis", "Jusqu'à", "終了時刻", "तक", "Hingga")
s("next_day", "(next day)", "(día siguiente)", "(dia seguinte)", "(nächster Tag)", "(lendemain)", "（翌日）",
  "(अगले दिन)", "(hari berikutnya)")
s("label", "Label", "Etiqueta", "Nome", "Bezeichnung", "Nom", "ラベル", "लेबल", "Label")
s("sound", "Sound", "Sonido", "Som", "Ton", "Sonnerie", "サウンド", "साउंड", "Suara")
s("sound_default", "Default", "Predeterminado", "Padrão", "Standard", "Par défaut", "デフォルト", "डिफ़ॉल्ट", "Default")
s("sound_silent", "Silent", "Silencio", "Silencioso", "Lautlos", "Silencieux", "サイレント", "साइलेंट", "Senyap")
s("sound_custom", "Custom", "Personalizado", "Personalizado", "Benutzerdefiniert", "Personnalisée", "カスタム",
  "कस्टम", "Kustom")
s("alarm_sound", "Alarm sound", "Sonido de alarma", "Som do alarme", "Weckton", "Sonnerie d'alarme", "アラーム音",
  "अलार्म साउंड", "Suara alarm")
s("vibrate", "Vibrate", "Vibrar", "Vibrar", "Vibrieren", "Vibreur", "バイブレーション", "वाइब्रेट", "Getar")
s("gradual_volume", "Gradually increase volume", "Subir el volumen poco a poco", "Aumentar o volume aos poucos",
  "Lautstärke langsam erhöhen", "Augmenter progressivement le volume", "音量を徐々に上げる",
  "धीरे-धीरे आवाज़ बढ़ाएं", "Naikkan volume bertahap")
s("ring_for", "Ring for", "Sonar durante", "Tocar por", "Klingeldauer", "Sonner pendant", "鳴動時間",
  "कितनी देर बजे", "Durasi bunyi")
s("delete_alarm", "Delete alarm", "Eliminar alarma", "Excluir alarme", "Wecker löschen", "Supprimer l'alarme",
  "アラームを削除", "अलार्म मिटाएं", "Hapus alarm")
s("alarm_time", "Alarm time", "Hora de la alarma", "Horário do alarme", "Weckzeit", "Heure de l'alarme",
  "アラーム時刻", "अलार्म का समय", "Waktu alarm")
s("ring_until", "Ring until", "Sonar hasta", "Tocar até", "Klingeln bis", "Sonner jusqu'à", "終了時刻",
  "कब तक बजे", "Bunyi hingga")
s("off_ring_once", "Off (ring once)", "No (sonar una vez)", "Desligado (tocar uma vez)", "Aus (einmal klingeln)",
  "Désactivé (sonner une fois)", "オフ（1回だけ鳴る）", "बंद (एक बार बजे)", "Nonaktif (bunyi sekali)")
s("snooze_length", "Snooze length", "Duración de la posposición", "Duração da soneca", "Schlummerdauer",
  "Durée de répétition", "スヌーズの長さ", "स्नूज़ की अवधि", "Durasi tunda")

# ---- Alarm list ---------------------------------------------------------------------------
s("alarms", "Alarms", "Alarmas", "Alarmes", "Wecker", "Alarmes", "アラーム", "अलार्म", "Alarm")
s("permissions_and_setup", "Permissions and setup", "Permisos y configuración", "Permissões e configuração",
  "Berechtigungen und Einrichtung", "Autorisations et configuration", "権限と設定", "अनुमतियां और सेटअप",
  "Izin dan penyiapan")
s("add_alarm", "Add alarm", "Añadir alarma", "Adicionar alarme", "Wecker hinzufügen", "Ajouter une alarme",
  "アラームを追加", "अलार्म जोड़ें", "Tambah alarm")
s("banner_setup_unfinished", "Alarms may not ring until setup is finished.",
  "Puede que las alarmas no suenen hasta terminar la configuración.",
  "Os alarmes podem não tocar até a configuração terminar.",
  "Wecker klingeln eventuell erst, wenn die Einrichtung abgeschlossen ist.",
  "Les alarmes risquent de ne pas sonner tant que la configuration n'est pas terminée.",
  "設定が完了するまで、アラームが鳴らない場合があります。",
  "सेटअप पूरा होने तक अलार्म शायद न बजें।",
  "Alarm mungkin tidak berbunyi sampai penyiapan selesai.")
s("fix", "Fix", "Arreglar", "Corrigir", "Beheben", "Corriger", "修正", "ठीक करें", "Perbaiki")
s("no_alarms", "No alarms", "No hay alarmas", "Nenhum alarme", "Keine Wecker", "Aucune alarme", "アラームはありません",
  "कोई अलार्म नहीं", "Tidak ada alarm")
s("empty_body", "Add an alarm that rings once, on certain days, or repeatedly every few minutes.",
  "Añade una alarma que suene una vez, ciertos días o cada pocos minutos.",
  "Adicione um alarme que toque uma vez, em certos dias ou a cada poucos minutos.",
  "Füge einen Wecker hinzu, der einmal, an bestimmten Tagen oder alle paar Minuten klingelt.",
  "Ajoutez une alarme qui sonne une fois, certains jours ou toutes les quelques minutes.",
  "1回だけ、特定の曜日、または数分おきに鳴るアラームを追加しましょう。",
  "ऐसा अलार्म जोड़ें जो एक बार, कुछ खास दिनों पर, या हर कुछ मिनट में बजे।",
  "Tambahkan alarm yang berbunyi sekali, pada hari tertentu, atau berulang setiap beberapa menit.")
s("next_alarm_in", "Next alarm in %1$s", "Próxima alarma en %1$s", "Próximo alarme em %1$s",
  "Nächster Wecker in %1$s", "Prochaine alarme dans %1$s", "次のアラームまで%1$s", "अगला अलार्म %1$s में",
  "Alarm berikutnya dalam %1$s")
s("all_off", "All alarms are off", "Todas las alarmas están desactivadas", "Todos os alarmes estão desligados",
  "Alle Wecker sind aus", "Toutes les alarmes sont désactivées", "すべてのアラームがオフです",
  "सभी अलार्म बंद हैं", "Semua alarm nonaktif")
s("banner_unreliable", "Alarms may not ring reliably.", "Puede que las alarmas no suenen bien.",
  "Os alarmes podem não tocar direito.", "Wecker klingeln eventuell nicht zuverlässig.",
  "Les alarmes risquent de ne pas sonner correctement.", "アラームが正しく鳴らない場合があります。",
  "अलार्म शायद ठीक से न बजें।", "Alarm mungkin tidak berbunyi dengan andal.")
s("banner_volume_off", "Alarm volume is off.", "El volumen de alarma está apagado.", "O volume do alarme está desligado.",
  "Die Weckerlautstärke ist aus.", "Le volume des alarmes est coupé.", "アラームの音量がオフです。",
  "अलार्म की आवाज़ बंद है।", "Volume alarm mati.")
s("turn_up", "Turn up", "Subir", "Aumentar", "Lauter", "Augmenter", "上げる", "बढ़ाएं", "Naikkan")

# ---- Setup ----------------------------------------------------------------------------------
s("setup_title_first", "Let's make sure your alarms ring", "Asegurémonos de que tus alarmas suenen",
  "Vamos garantir que seus alarmes toquem", "Damit deine Wecker zuverlässig klingeln",
  "Vérifions que vos alarmes sonnent", "アラームが鳴るように設定しましょう", "पक्का करें कि आपके अलार्म बजें",
  "Pastikan alarm Anda berbunyi")
s("setup_title", "Setup", "Configuración", "Configuração", "Einrichtung", "Configuration", "設定", "सेटअप",
  "Penyiapan")
s("setup_intro",
  "Android needs your permission for a few things so alarms go off on time, even when your phone is locked or asleep.",
  "Android necesita tu permiso para algunas cosas para que las alarmas suenen a tiempo, incluso con el teléfono bloqueado o en reposo.",
  "O Android precisa da sua permissão para algumas coisas para que os alarmes toquem na hora, mesmo com o celular bloqueado ou em repouso.",
  "Android braucht für ein paar Dinge deine Erlaubnis, damit Wecker pünktlich klingeln, auch wenn das Handy gesperrt ist oder ruht.",
  "Android a besoin de votre autorisation pour quelques éléments afin que les alarmes sonnent à l'heure, même téléphone verrouillé ou en veille.",
  "スマホがロック中やスリープ中でもアラームが時間どおりに鳴るよう、Androidでいくつかの許可が必要です。",
  "फ़ोन लॉक हो या स्लीप में हो, तब भी अलार्म समय पर बजें, इसके लिए Android को कुछ अनुमतियां चाहिए।",
  "Android memerlukan izin Anda untuk beberapa hal agar alarm berbunyi tepat waktu, meskipun ponsel terkunci atau dalam mode tidur.")
s("step_notifications", "Notifications", "Notificaciones", "Notificações", "Benachrichtigungen", "Notifications", "通知",
  "सूचनाएं", "Notifikasi")
s("step_notifications_body", "Shows the ringing alarm with Snooze and Dismiss.",
  "Muestra la alarma que suena con Posponer y Descartar.",
  "Mostra o alarme tocando com Soneca e Dispensar.",
  "Zeigt den klingelnden Wecker mit Schlummern und Beenden.",
  "Affiche l'alarme qui sonne avec Répéter et Arrêter.",
  "鳴っているアラームをスヌーズ・停止ボタン付きで表示します。",
  "बजते अलार्म को स्नूज़ और बंद करें के साथ दिखाता है।",
  "Menampilkan alarm yang berbunyi dengan tombol Tunda dan Matikan.")
s("allow", "Allow", "Permitir", "Permitir", "Erlauben", "Autoriser", "許可", "अनुमति दें", "Izinkan")
s("step_channel", "Alarm notifications", "Notificaciones de alarma", "Notificações de alarme",
  "Wecker-Benachrichtigungen", "Notifications d'alarme", "アラームの通知", "अलार्म सूचनाएं", "Notifikasi alarm")
s("step_channel_body", "The \"%1$s\" category is turned off. Turn it back on.",
  "La categoría \"%1$s\" está desactivada. Vuelve a activarla.",
  "A categoria \"%1$s\" está desativada. Ative de novo.",
  "Die Kategorie „%1$s\" ist deaktiviert. Schalte sie wieder ein.",
  "La catégorie « %1$s » est désactivée. Réactivez-la.",
  "「%1$s」カテゴリがオフになっています。オンに戻してください。",
  "\"%1$s\" श्रेणी बंद है। इसे फिर से चालू करें।",
  "Kategori \"%1$s\" nonaktif. Aktifkan kembali.")
s("open", "Open", "Abrir", "Abrir", "Öffnen", "Ouvrir", "開く", "खोलें", "Buka")
s("step_lock", "Show on lock screen", "Mostrar en la pantalla de bloqueo", "Mostrar na tela de bloqueio",
  "Auf Sperrbildschirm anzeigen", "Afficher sur l'écran de verrouillage", "ロック画面に表示",
  "लॉक स्क्रीन पर दिखाएं", "Tampilkan di layar kunci")
s("step_lock_body", "Lets alarms wake your screen when your phone is locked.",
  "Permite que las alarmas enciendan la pantalla cuando el teléfono está bloqueado.",
  "Permite que os alarmes acendam a tela quando o celular está bloqueado.",
  "Damit Wecker den Bildschirm einschalten, wenn das Handy gesperrt ist.",
  "Permet aux alarmes d'allumer l'écran quand le téléphone est verrouillé.",
  "スマホがロック中でも、アラームで画面が点灯するようにします。",
  "फ़ोन लॉक होने पर अलार्म स्क्रीन को चालू कर सके।",
  "Memungkinkan alarm menyalakan layar saat ponsel terkunci.")
s("turn_on_switch", "Turn on the switch on the next screen.", "Activa el interruptor en la siguiente pantalla.",
  "Ative a chave na próxima tela.", "Aktiviere auf dem nächsten Bildschirm den Schalter.",
  "Activez l'interrupteur sur l'écran suivant.", "次の画面でスイッチをオンにしてください。",
  "अगली स्क्रीन पर स्विच चालू करें।", "Aktifkan tombol di layar berikutnya.")
s("step_exact", "Alarms & reminders", "Alarmas y recordatorios", "Alarmes e lembretes", "Wecker und Erinnerungen",
  "Alarmes et rappels", "アラームとリマインダー", "अलार्म और रिमाइंडर", "Alarm & pengingat")
s("step_exact_body", "Lets alarms ring at the exact minute.", "Permite que las alarmas suenen en el minuto exacto.",
  "Permite que os alarmes toquem no minuto exato.", "Damit Wecker auf die Minute genau klingeln.",
  "Permet aux alarmes de sonner à la minute près.", "アラームを正確な時刻に鳴らせるようにします。",
  "अलार्म को ठीक उसी मिनट पर बजने देता है।", "Memungkinkan alarm berbunyi tepat di menit yang ditentukan.")
s("step_battery", "Run in background (recommended)", "Ejecutar en segundo plano (recomendado)",
  "Executar em segundo plano (recomendado)", "Im Hintergrund ausführen (empfohlen)",
  "Exécuter en arrière-plan (recommandé)", "バックグラウンドで実行（推奨）", "बैकग्राउंड में चलाएं (सुझाया गया)",
  "Jalankan di latar belakang (disarankan)")
s("step_battery_body",
  "Some phones pause apps to save battery, which can silence alarms. Tap Allow, then Allow again on the prompt.",
  "Algunos teléfonos pausan apps para ahorrar batería, y eso puede silenciar las alarmas. Toca Permitir y luego Permitir otra vez en el aviso.",
  "Alguns celulares pausam apps para economizar bateria, o que pode silenciar alarmes. Toque em Permitir e depois em Permitir de novo no aviso.",
  "Manche Handys pausieren Apps, um Akku zu sparen. Dann bleiben Wecker eventuell stumm. Tippe auf Erlauben und im Dialog noch einmal auf Erlauben.",
  "Certains téléphones mettent les applis en pause pour économiser la batterie, ce qui peut empêcher les alarmes de sonner. Appuyez sur Autoriser, puis à nouveau sur Autoriser.",
  "電池を節約するためにアプリを一時停止するスマホでは、アラームが鳴らないことがあります。［許可］をタップし、表示された画面でもう一度［許可］をタップしてください。",
  "कुछ फ़ोन बैटरी बचाने के लिए ऐप रोक देते हैं, जिससे अलार्म नहीं बजते। अनुमति दें पर टैप करें, फिर दिखने वाले संदेश में दोबारा अनुमति दें।",
  "Beberapa ponsel menjeda aplikasi untuk menghemat baterai, sehingga alarm bisa tidak berbunyi. Ketuk Izinkan, lalu Izinkan lagi pada dialog.")
s("step_volume", "Alarm volume", "Volumen de alarma", "Volume do alarme", "Weckerlautstärke", "Volume des alarmes",
  "アラームの音量", "अलार्म की आवाज़", "Volume alarm")
s("step_volume_body", "Your alarm volume is set to zero.", "El volumen de alarma está en cero.",
  "O volume do alarme está no zero.", "Deine Weckerlautstärke steht auf null.",
  "Le volume des alarmes est à zéro.", "アラームの音量がゼロになっています。", "आपके अलार्म की आवाज़ शून्य पर है।",
  "Volume alarm Anda nol.")
s("privacy_note", "Simple Repeat Alarm collects no data and never uses the internet. Privacy policy",
  "Simple Repeat Alarm no recopila datos y nunca usa internet. Política de privacidad",
  "O Simple Repeat Alarm não coleta dados e nunca usa a internet. Política de privacidade",
  "Simple Repeat Alarm sammelt keine Daten und nutzt nie das Internet. Datenschutzerklärung",
  "Simple Repeat Alarm ne collecte aucune donnée et n'utilise jamais Internet. Politique de confidentialité",
  "Simple Repeat Alarmはデータを収集せず、インターネットも使用しません。プライバシーポリシー",
  "Simple Repeat Alarm कोई डेटा इकट्ठा नहीं करता और कभी इंटरनेट इस्तेमाल नहीं करता। निजता नीति",
  "Simple Repeat Alarm tidak mengumpulkan data dan tidak pernah menggunakan internet. Kebijakan privasi")
s("get_started", "Get started", "Empezar", "Começar", "Los geht's", "Commencer", "はじめる", "शुरू करें", "Mulai")
s("done", "Done", "Listo", "Concluído", "Fertig", "OK", "完了", "हो गया", "Selesai")
s("skip_for_now", "Skip for now", "Omitir por ahora", "Pular por enquanto", "Erst einmal überspringen",
  "Ignorer pour l'instant", "今はスキップ", "अभी छोड़ें", "Lewati dulu")

# ---- Ring screen --------------------------------------------------------------------------
s("snooze_for", "Snooze · %1$d min", "Posponer · %1$d min", "Soneca · %1$d min", "Schlummern · %1$d Min.",
  "Répéter · %1$d min", "スヌーズ · %1$d分", "स्नूज़ · %1$d मिनट", "Tunda · %1$d mnt")

# ---- iOS only (also generated into Android resources; unused there) ---------------------------
s("alarm_access_off", "Alarm access is off", "El acceso a alarmas está desactivado", "O acesso a alarmes está desativado",
  "Wecker-Zugriff ist aus", "L'accès aux alarmes est désactivé", "アラームへのアクセスがオフです",
  "अलार्म ऐक्सेस बंद है", "Akses alarm nonaktif")
s("alarm_access_off_banner", "Alarm access is off. Alarms won't ring.",
  "El acceso a alarmas está desactivado. Las alarmas no sonarán.",
  "O acesso a alarmes está desativado. Os alarmes não vão tocar.",
  "Wecker-Zugriff ist aus. Wecker klingeln nicht.",
  "L'accès aux alarmes est désactivé. Les alarmes ne sonneront pas.",
  "アラームへのアクセスがオフです。アラームは鳴りません。",
  "अलार्म ऐक्सेस बंद है। अलार्म नहीं बजेंगे।",
  "Akses alarm nonaktif. Alarm tidak akan berbunyi.")
s("delete", "Delete", "Eliminar", "Excluir", "Löschen", "Supprimer", "削除", "मिटाएं", "Hapus")
s("enabled", "Enabled", "Activada", "Ativado", "Aktiv", "Activée", "オン", "चालू", "Aktif")
s("time", "Time", "Hora", "Horário", "Uhrzeit", "Heure", "時刻", "समय", "Waktu")
s("ios_sound_note", "Alarms use your iPhone's alarm sound and ring even in Silent mode.",
  "Las alarmas usan el sonido de alarma de tu iPhone y suenan incluso en modo Silencio.",
  "Os alarmes usam o som de alarme do seu iPhone e tocam mesmo no modo Silencioso.",
  "Wecker nutzen den Weckton deines iPhone und klingeln auch im Lautlos-Modus.",
  "Les alarmes utilisent la sonnerie d'alarme de votre iPhone et sonnent même en mode silencieux.",
  "アラームはiPhoneのアラーム音を使い、消音モードでも鳴ります。",
  "अलार्म आपके iPhone की अलार्म साउंड इस्तेमाल करते हैं और साइलेंट मोड में भी बजते हैं।",
  "Alarm menggunakan suara alarm iPhone Anda dan tetap berbunyi dalam mode Senyap.")
s("delete_confirm", "Delete this alarm?", "¿Eliminar esta alarma?", "Excluir este alarme?", "Diesen Wecker löschen?",
  "Supprimer cette alarme ?", "このアラームを削除しますか？", "यह अलार्म मिटाएं?", "Hapus alarm ini?")
s("not_now", "Not now", "Ahora no", "Agora não", "Nicht jetzt", "Plus tard", "あとで", "अभी नहीं", "Nanti saja")
s("setup_ios_title", "Let your alarms ring", "Deja que tus alarmas suenen", "Deixe seus alarmes tocarem",
  "Lass deine Wecker klingeln", "Laissez vos alarmes sonner", "アラームが鳴るようにしましょう",
  "अपने अलार्म बजने दें", "Biarkan alarm Anda berbunyi")
s("setup_ios_title_denied", "Alarms are turned off", "Las alarmas están desactivadas", "Os alarmes estão desativados",
  "Wecker sind deaktiviert", "Les alarmes sont désactivées", "アラームがオフになっています", "अलार्म बंद हैं",
  "Alarm dinonaktifkan")
s("setup_ios_point_silent", "Rings even in Silent mode and Focus", "Suena incluso en modo Silencio y Concentración",
  "Toca mesmo no modo Silencioso e Foco", "Klingelt auch im Lautlos- und Fokus-Modus",
  "Sonne même en mode silencieux et Concentration", "消音モードや集中モードでも鳴ります",
  "साइलेंट मोड और फ़ोकस में भी बजता है", "Tetap berbunyi dalam mode Senyap dan Fokus")
s("setup_ios_point_lock", "Full-screen alert on the Lock Screen", "Alerta a pantalla completa en la pantalla bloqueada",
  "Alerta em tela cheia na Tela Bloqueada", "Vollbild-Hinweis auf dem Sperrbildschirm",
  "Alerte en plein écran sur l'écran verrouillé", "ロック画面に全画面で表示", "लॉक स्क्रीन पर फ़ुल-स्क्रीन अलर्ट",
  "Peringatan layar penuh di Layar Terkunci")
s("setup_ios_point_snooze", "Snooze from the alert or Dynamic Island", "Pospón desde la alerta o la Dynamic Island",
  "Soneca pelo alerta ou pela Dynamic Island", "Schlummern über den Hinweis oder die Dynamic Island",
  "Répétez depuis l'alerte ou la Dynamic Island", "アラートやDynamic Islandからスヌーズ",
  "अलर्ट या Dynamic Island से स्नूज़ करें", "Tunda dari peringatan atau Dynamic Island")
s("open_settings", "Open Settings", "Abrir Ajustes", "Abrir Ajustes", "Einstellungen öffnen", "Ouvrir Réglages",
  "設定を開く", "सेटिंग खोलें", "Buka Pengaturan")
s("allow_alarms", "Allow Alarms", "Permitir alarmas", "Permitir alarmes", "Wecker erlauben", "Autoriser les alarmes",
  "アラームを許可", "अलार्म की अनुमति दें", "Izinkan Alarm")
s("setup_ios_body_denied",
  "Simple Repeat Alarm can't ring without alarm access. Open Settings, then turn on Alarms for Repeat Alarm.",
  "Simple Repeat Alarm no puede sonar sin acceso a alarmas. Abre Ajustes y activa Alarmas para Repeat Alarm.",
  "O Simple Repeat Alarm não pode tocar sem acesso a alarmes. Abra Ajustes e ative Alarmes para o Repeat Alarm.",
  "Simple Repeat Alarm kann ohne Wecker-Zugriff nicht klingeln. Öffne die Einstellungen und aktiviere Wecker für Repeat Alarm.",
  "Simple Repeat Alarm ne peut pas sonner sans accès aux alarmes. Ouvrez Réglages, puis activez Alarmes pour Repeat Alarm.",
  "Simple Repeat Alarmはアラームへのアクセスがないと鳴りません。設定を開き、Repeat Alarmの「アラーム」をオンにしてください。",
  "अलार्म ऐक्सेस के बिना Simple Repeat Alarm नहीं बज सकता। सेटिंग खोलें, फिर Repeat Alarm के लिए अलार्म चालू करें।",
  "Simple Repeat Alarm tidak bisa berbunyi tanpa akses alarm. Buka Pengaturan, lalu aktifkan Alarm untuk Repeat Alarm.")
s("setup_ios_body", "iOS asks once for permission to schedule alarms. Without it, nothing can ring.",
  "iOS pide una sola vez permiso para programar alarmas. Sin él, nada puede sonar.",
  "O iOS pede uma única vez permissão para agendar alarmes. Sem ela, nada pode tocar.",
  "iOS fragt einmal nach der Erlaubnis, Wecker zu planen. Ohne sie kann nichts klingeln.",
  "iOS demande une seule fois l'autorisation de programmer des alarmes. Sans elle, rien ne peut sonner.",
  "iOSはアラームの設定許可を1回だけ求めます。許可しないと、アラームは鳴りません。",
  "iOS अलार्म शेड्यूल करने की अनुमति एक बार मांगता है। इसके बिना कुछ भी नहीं बज सकता।",
  "iOS meminta izin sekali untuk menjadwalkan alarm. Tanpa izin itu, tidak ada yang bisa berbunyi.")
s("error_title", "Something went wrong", "Algo salió mal", "Algo deu errado", "Etwas ist schiefgelaufen",
  "Une erreur s'est produite", "問題が発生しました", "कुछ गलत हो गया", "Terjadi masalah")
s("error_schedule", "Couldn't schedule this alarm. %1$s", "No se pudo programar esta alarma. %1$s",
  "Não foi possível agendar este alarme. %1$s", "Dieser Wecker konnte nicht geplant werden. %1$s",
  "Impossible de programmer cette alarme. %1$s", "このアラームを設定できませんでした。%1$s",
  "यह अलार्म शेड्यूल नहीं हो सका। %1$s", "Tidak dapat menjadwalkan alarm ini. %1$s")
s("error_save", "Couldn't save alarms. %1$s", "No se pudieron guardar las alarmas. %1$s",
  "Não foi possível salvar os alarmes. %1$s", "Wecker konnten nicht gespeichert werden. %1$s",
  "Impossible d'enregistrer les alarmes. %1$s", "アラームを保存できませんでした。%1$s",
  "अलार्म सेव नहीं हो सके। %1$s", "Tidak dapat menyimpan alarm. %1$s")
s("stop", "Stop", "Detener", "Parar", "Stopp", "Arrêter", "停止", "बंद करें", "Berhenti")
s("pause", "Pause", "Pausar", "Pausar", "Pause", "Pause", "一時停止", "रोकें", "Jeda")
s("resume", "Resume", "Reanudar", "Retomar", "Fortsetzen", "Reprendre", "再開", "फिर शुरू करें", "Lanjutkan")
s("snoozing", "Snoozing", "Pospuesta", "Em soneca", "Schlummert", "Répétition", "スヌーズ中", "स्नूज़ पर", "Ditunda")
s("snoozing_title", "Snoozing · %1$s", "Pospuesta · %1$s", "Em soneca · %1$s", "Schlummert · %1$s",
  "Répétition · %1$s", "スヌーズ中 · %1$s", "स्नूज़ पर · %1$s", "Ditunda · %1$s")
s("snooze_paused", "Snooze paused", "Posposición en pausa", "Soneca pausada", "Schlummern pausiert",
  "Répétition en pause", "スヌーズ一時停止中", "स्नूज़ रुका हुआ", "Tunda dijeda")
s("ringing", "Ringing", "Sonando", "Tocando", "Klingelt", "Sonne", "鳴動中", "बज रहा है", "Berbunyi")
s("too_many_rings", "That's %1$d rings. Choose a longer interval or an earlier end time (up to %2$d).",
  "Son %1$d veces. Elige un intervalo más largo o una hora de fin más temprana (hasta %2$d).",
  "São %1$d toques. Escolha um intervalo maior ou um horário final mais cedo (até %2$d).",
  "Das sind %1$d Klingeltöne. Wähle ein längeres Intervall oder eine frühere Endzeit (höchstens %2$d).",
  "Cela fait %1$d sonneries. Choisissez un intervalle plus long ou une heure de fin plus tôt (%2$d au maximum).",
  "%1$d回鳴ります。間隔を長くするか、終了時刻を早めてください（最大%2$d回）。",
  "यह %1$d बार बजेगा। लंबा अंतराल या पहले का समाप्ति समय चुनें (ज़्यादा से ज़्यादा %2$d)।",
  "Itu %1$d kali bunyi. Pilih interval lebih lama atau waktu selesai lebih awal (maksimal %2$d).")

# iOS Info.plist strings (shown by the system permission prompt).
INFOPLIST = {
    "NSAlarmKitUsageDescription": dict(
        en="Simple Repeat Alarm schedules the alarms you create so they ring on time, even in Silent mode or a Focus.",
        es="Simple Repeat Alarm programa las alarmas que creas para que suenen a tiempo, incluso en modo Silencio o Concentración.",
        pt="O Simple Repeat Alarm agenda os alarmes que você cria para que toquem na hora, mesmo no modo Silencioso ou Foco.",
        de="Simple Repeat Alarm plant deine Wecker, damit sie pünktlich klingeln, auch im Lautlos- oder Fokus-Modus.",
        fr="Simple Repeat Alarm programme les alarmes que vous créez pour qu'elles sonnent à l'heure, même en mode silencieux ou Concentration.",
        ja="Simple Repeat Alarmは、作成したアラームが消音モードや集中モード中でも時間どおりに鳴るようにスケジュールします。",
        hi="Simple Repeat Alarm आपके बनाए अलार्म शेड्यूल करता है ताकि वे साइलेंट मोड या फ़ोकस में भी समय पर बजें।",
        id="Simple Repeat Alarm menjadwalkan alarm yang Anda buat agar berbunyi tepat waktu, bahkan dalam mode Senyap atau Fokus.",
    ),
}

# ---- Plurals ------------------------------------------------------------------------------
P = {}


def p(key, **langs):
    # Spanish, French and Portuguese have a "many" category (millions); it reads like "other".
    for lang in ("es", "fr", "pt"):
        langs[lang].setdefault("many", langs[lang]["other"])
    P[key] = langs


p("interval_hours",
  en=dict(one="%d hour", other="%d hours"), es=dict(one="%d hora", other="%d horas"),
  pt=dict(one="%d hora", other="%d horas"), de=dict(one="%d Stunde", other="%d Stunden"),
  fr=dict(one="%d heure", other="%d heures"), ja=dict(other="%d時間"),
  hi=dict(one="%d घंटा", other="%d घंटे"), id=dict(other="%d jam"))
p("n_days",
  en=dict(one="%d day", other="%d days"), es=dict(one="%d día", other="%d días"),
  pt=dict(one="%d dia", other="%d dias"), de=dict(one="%d Tag", other="%d Tagen"),
  fr=dict(one="%d jour", other="%d jours"), ja=dict(other="%d日"),
  hi=dict(one="%d दिन", other="%d दिन"), id=dict(other="%d hari"))
p("n_hours",
  en=dict(one="%d hour", other="%d hours"), es=dict(one="%d hora", other="%d horas"),
  pt=dict(one="%d hora", other="%d horas"), de=dict(one="%d Stunde", other="%d Stunden"),
  fr=dict(one="%d heure", other="%d heures"), ja=dict(other="%d時間"),
  hi=dict(one="%d घंटे", other="%d घंटे"), id=dict(other="%d jam"))
p("n_minutes",
  en=dict(one="%d minute", other="%d minutes"), es=dict(one="%d minuto", other="%d minutos"),
  pt=dict(one="%d minuto", other="%d minutos"), de=dict(one="%d Minute", other="%d Minuten"),
  fr=dict(one="%d minute", other="%d minutes"), ja=dict(other="%d分"),
  hi=dict(one="%d मिनट", other="%d मिनट"), id=dict(other="%d menit"))
p("rings_range",
  en=dict(one="%1$d ring, %2$s to %3$s", other="%1$d rings, %2$s to %3$s"),
  es=dict(one="%1$d vez, de %2$s a %3$s", other="%1$d veces, de %2$s a %3$s"),
  pt=dict(one="%1$d toque, das %2$s às %3$s", other="%1$d toques, das %2$s às %3$s"),
  de=dict(one="%1$d-mal, %2$s bis %3$s", other="%1$d-mal, %2$s bis %3$s"),
  fr=dict(one="%1$d sonnerie, de %2$s à %3$s", other="%1$d sonneries, de %2$s à %3$s"),
  ja=dict(other="%2$s〜%3$s、%1$d回"),
  hi=dict(one="%1$d बार, %2$s से %3$s तक", other="%1$d बार, %2$s से %3$s तक"),
  id=dict(other="%1$d kali, %2$s sampai %3$s"))

# ---- More languages, one file each in tools/i18n_langs/ ---------------------------------------
# Each file defines CODE (iOS/xcstrings code), ANDROID (values-folder suffix), STRINGS, PLURALS
# and ALARMKIT_USAGE, using the same keys as above.
def load_extra_languages():
    import importlib.util
    for f in sorted((ROOT / "tools" / "i18n_langs").glob("*.py")):
        spec = importlib.util.spec_from_file_location(f.stem, f)
        m = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(m)
        LANGS[m.CODE] = m.ANDROID
        for k, v in m.STRINGS.items():
            assert k in S, f"{f.name}: unknown key {k}"
            S[k][m.CODE] = v
        for k, forms in m.PLURALS.items():
            assert k in P, f"{f.name}: unknown plural {k}"
            P[k][m.CODE] = forms
        INFOPLIST["NSAlarmKitUsageDescription"][m.CODE] = m.ALARMKIT_USAGE


load_extra_languages()

# Android-only strings that stay English everywhere.
UNTRANSLATED = {"app_name": "Simple Repeat Alarm"}


# ---- Generators -----------------------------------------------------------------------------
def android_text(t):
    t = escape(t).replace("'", "\\'").replace('"', '\\"')
    if t != t.strip():
        t = f'"{t}"'
    return t


def write_android():
    for lang, suffix in LANGS.items():
        lines = ["<?xml version=\"1.0\" encoding=\"utf-8\"?>",
                 "<!-- Generated by tools/i18n.py. Edit that file, not this one. -->", "<!-- Some strings are used only by the iOS app. -->",
                 "<resources xmlns:tools=\"http://schemas.android.com/tools\" tools:ignore=\"UnusedResources,Typos\">"]
        if lang == "en":
            for k, v in UNTRANSLATED.items():
                lines.append(f'    <string name="{k}" translatable="false">{android_text(v)}</string>')
        for k, v in S.items():
            fmt = ' formatted="false"' if "%" in v[lang] and "$" not in v[lang] else ""
            lines.append(f'    <string name="{k}"{fmt}>{android_text(v[lang])}</string>')
        for k, v in P.items():
            lines.append(f'    <plurals name="{k}">')
            for q, t in v[lang].items():
                lines.append(f'        <item quantity="{q}">{android_text(t)}</item>')
            lines.append("    </plurals>")
        lines.append("</resources>")
        d = ROOT / "android/app/src/main/res" / f"values{suffix}"
        d.mkdir(exist_ok=True)
        (d / "strings.xml").write_text("\n".join(lines) + "\n", encoding="utf-8")


def ios_fmt(t):
    # Android %1$s / %1$d / %d -> iOS %1$@ / %1$lld / %lld
    import re
    t = re.sub(r"%(\d+\$)?s", lambda m: f"%{m.group(1) or ''}@", t)
    t = re.sub(r"%(\d+\$)?d", lambda m: f"%{m.group(1) or ''}lld", t)
    return t


def write_ios():
    strings = {}
    for k, v in S.items():
        strings[k] = {"extractionState": "manual", "localizations": {
            lang: {"stringUnit": {"state": "translated", "value": ios_fmt(t)}} for lang, t in v.items()}}
    for k, v in P.items():
        strings[k] = {"extractionState": "manual", "localizations": {
            lang: {"variations": {"plural": {q: {"stringUnit": {"state": "translated", "value": ios_fmt(t)}}
                                             for q, t in forms.items()}}}
            for lang, forms in v.items()}}
    out = {"sourceLanguage": "en", "strings": dict(sorted(strings.items())), "version": "1.0"}
    # In Shared/ so both the app and the widget extension compile it.
    path = ROOT / "ios/Shared/Localizable.xcstrings"
    path.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    plist = {k: {"extractionState": "manual", "localizations": {
        lang: {"stringUnit": {"state": "translated", "value": t}} for lang, t in v.items()}}
        for k, v in INFOPLIST.items()}
    path = ROOT / "ios/SimpleRepeatAlarm/InfoPlist.xcstrings"
    path.write_text(json.dumps({"sourceLanguage": "en", "strings": plist, "version": "1.0"},
                               ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def placeholders(t):
    import re
    return sorted(re.findall(r"%(?:\d+\$)?[sd]", t))


def check():
    for k, v in S.items():
        assert set(v) == set(LANGS), f"{k}: missing languages"
        for lang, t in v.items():
            assert placeholders(t) == placeholders(v["en"]), f"{k} [{lang}]: placeholders differ from English"
    for k, v in P.items():
        assert set(v) == set(LANGS), f"{k}: missing languages"
        want = placeholders(v["en"]["other"])
        for lang, forms in v.items():
            assert "other" in forms, f"{k} [{lang}]: no 'other' form"
            for q, t in forms.items():
                assert placeholders(t) == want, f"{k} [{lang}/{q}]: placeholders differ from English"


if __name__ == "__main__":
    check()
    write_android()
    write_ios()
    print(f"{len(S)} strings, {len(P)} plurals, {len(LANGS)} languages")
