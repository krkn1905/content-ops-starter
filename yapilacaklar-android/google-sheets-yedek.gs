/**
 * Ajanda+ – Google Sheets yedeği
 *
 * Kurulum:
 *  1) Yedeğin duracağı Google E-Tablosunu açın.
 *  2) Uzantılar → Apps Script. İçindekini silip bu dosyanın tamamını yapıştırın, kaydedin.
 *  3) Dağıt → Yeni dağıtım → Tür: Web uygulaması
 *       Şu kullanıcı olarak çalıştır: Ben
 *       Erişimi olanlar: Herkes
 *     Dağıt'a basın, Google'ın istediği izinleri verin.
 *  4) Verilen ".../exec" adresini Ajanda+ → Ayarlar → Google Sheets yedeği alanına yapıştırın.
 *
 * Güvenlik: E-tablo, ilk yedeği gönderen ortak listeye (aile koduna) bağlanır;
 * başka bir koddan gelen istekler reddedilir. Bağlantıyı sıfırlamak için
 * Proje ayarları → Komut dosyası özellikleri'nden "AILE" özelliğini silin.
 */
function doPost(e) {
  var data = JSON.parse(e.postData.contents);
  var props = PropertiesService.getScriptProperties();
  var owner = props.getProperty('AILE');
  if (!data.family) return out('hatalı istek');
  if (!owner) {
    props.setProperty('AILE', data.family);
    owner = data.family;
  }
  if (owner !== data.family) return out('yetkisiz');

  var lock = LockService.getScriptLock();
  lock.waitLock(30000);
  try {
    var ss = SpreadsheetApp.getActiveSpreadsheet();
    Object.keys(data.sheets).forEach(function (name) {
      var rows = data.sheets[name].map(function (row) { return row.map(safe); });
      var sh = ss.getSheetByName(name) || ss.insertSheet(name);
      sh.clearContents();
      if (rows.length) {
        var width = rows.reduce(function (m, r) { return Math.max(m, r.length); }, 0);
        rows = rows.map(function (r) { while (r.length < width) r.push(''); return r; });
        sh.getRange(1, 1, rows.length, width).setValues(rows);
        sh.getRange(1, 1, 1, width).setFontWeight('bold');
        sh.setFrozenRows(1);
      }
    });
    var info = ss.getSheetByName('Yedek bilgisi') || ss.insertSheet('Yedek bilgisi');
    info.getRange(1, 1, 1, 2).setValues([['Son yedek', new Date()]]);
    // İlk boş sayfayı (Sayfa1) kaldır.
    ['Sayfa1', 'Sheet1'].forEach(function (n) {
      var s = ss.getSheetByName(n);
      if (s && ss.getSheets().length > 1 && s.getLastRow() === 0) ss.deleteSheet(s);
    });
  } finally {
    lock.releaseLock();
  }
  return out('tamam');
}

/** "=", "+", "-", "@" ile başlayan yazılar formül olarak çalışmasın. */
function safe(v) {
  if (typeof v === 'string' && /^[=+\-@]/.test(v)) return "'" + v;
  return v;
}

function out(text) {
  return ContentService.createTextOutput(text);
}
