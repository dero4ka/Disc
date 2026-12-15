УСТАНОВКА
1. Скачай официальный шаблон: https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle
2. В шаблоне удали папку src/main/java/com/example (пример) и src/main/templates/META-INF/neoforge.mods.toml.
3. Скопируй сюда папку src/ из этого архива (с заменой).
4. В gradle.properties шаблона поставь:
     mod_id=throwndiscs
     mod_group_id=net.throwndiscs
   (если шаблон ругается на neoforge.mods.toml - проверь, что в нём нет ${...} переменных, которых нет в gradle.properties)
5. ./gradlew runClient

АВТОСБОРКА НА GITHUB
1. Залей весь проект (вместе с gradlew, gradle/, build.gradle из шаблона и папкой .github) в свой репозиторий.
2. Каждый push в main/master собирает мод: вкладка Actions -> последний запуск -> Artifacts -> throwndiscs-jar.
3. Релиз с jar-файлом:  git tag v1.0.0 && git push origin v1.0.0
   (jar появится в разделе Releases).

БЫСТРАЯ ЗАЛИВКА
Запусти push-to-github.bat (двойной клик). Он сам: создаёт git-репозиторий и .gitignore, создаёт репозиторий на GitHub (если установлен gh) или просит ссылку, делает commit и push, по желанию ставит тег релиза.
