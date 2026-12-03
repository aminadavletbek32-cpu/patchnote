# PatchNote — КазНУ им. аль-Фараби (Python Flet Desktop & Mobile)

Система из двух нативных программ на базе **Python Flet** с общей синхронизированной базой данных `patchnote_kaznu.db` (SQLite WAL + автообновление каждые 2.5 сек) и 8 предзагруженными демо-заявками КазНУ.

## Быстрый запуск
1. Установите Python 3.10+ и зависимости:
   ```bash
   cd python_flet
   pip install -r requirements.txt
   ```
2. Запустите десктопную программу Администратора (1280x800):
   ```bash
   python admin_desktop.py
   ```
3. В отдельном окне терминала запустите мобильное приложение Пользователя и Персонала (390x844):
   ```bash
   python mobile_app.py
   ```

## Сборка в `.exe` (Windows) через `flet pack`
```bash
pip install pyinstaller
flet pack admin_desktop.py --name "PatchNote_Admin_KazNU" --icon "казну.png" --add-data "казну.png;."
flet pack mobile_app.py --name "PatchNote_Mobile_KazNU" --icon "казну.png" --add-data "казну.png;."
```
Готовые `.exe` файлы появятся в папке `dist/`.

## Сборка мобильного `.apk` (Android) для версии на Python Flet
Для сборки мобильного приложения `mobile_app.py` в `.apk` (требуется Flutter SDK и Android SDK):
```bash
flet build apk --project patchnote_kaznu --product "PatchNote" --org "kz.kaznu.patchnote"
```
Готовый файл будет создан в `build/apk/app-release.apk`.

