Thrown Discs - NeoForge 1.21.1

Проект полный (с gradlew и шаблоном MDK), ничего докачивать не нужно.
1. Распакуй архив.
2. Двойной клик по push-to-github.bat - он зальёт всё в репозиторий Disc на GitHub.
3. На GitHub во вкладке Actions пойдёт сборка; jar будет в Artifacts.
   Релиз: git tag v1.0.0 && git push origin v1.0.0 (или введи тег в push-to-github.bat).
Локальный запуск игры: gradlew runClient
