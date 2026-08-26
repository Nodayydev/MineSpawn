# MineSpawn

Paper/Bukkit plugin a `/lobby`, `/spawn` és `/vilag` parancsokhoz.

## Beállítás

Az első indításkor a plugin létrehozza ezt a fájlt:

`plugins/MineSpawn/config.yml`

Itt módosítható a Vilag neve, a lobby és világ-spawn koordinátája, az automatikus mentés gyakorisága, továbbá minden üzenet. A helyeknél `yaw` és `pitch` is megadható.

A játékosok utolsó pozíciói a `worlds:` alatt felsorolt minden világban külön tárolódnak a `plugins/MineSpawn/data.yml` fájlban. A kulcs egyben parancsnév is: a `remenyhc: remenyhc` sor létrehozza a `/remenyhc` parancsot. Új világ felvételéhez elég új sort hozzáadni a `worlds:` szekcióhoz, majd futtatni a `/minespawn reload` parancsot. Ha a játékosnak még nincs mentett helye, a plugin a világ Minecraft-spawnjára viszi; ezt felülírhatod egy `locations.<kulcs>-spawn` bejegyzéssel.

## Parancsok

- `/lobby` – a konfigurált lobby helyre teleportál.
- `/spawn` – az aktuális világ saját spawnjára teleportál. A `locations.<világ-kulcs>-spawn` bejegyzéssel állítható be; ennek hiányában a Minecraft világ-spawnját használja.
- `/vilag` – az utolsó mentett Vilag-beli helyre, ennek hiányában a világ-spawnra teleportál.
- `/minespawn reload` – újratölti a konfigurációt (`minespawn.admin`, alapértelmezetten OP).

## Fordítás

Java 21 és Maven szükséges:

```bash
mvn package
```

Az elkészült fájl: `target/MineSpawn.jar`.
