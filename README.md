# Divine (Forge 1.20.1) - มอดแยกต่างหาก

มอดนี้ไม่มีโค้ดของ GOD หรือ yinyang อยู่ข้างใน ใช้ repo แยกชื่อ divine

1. สร้าง repo ใหม่บน GitHub ชื่อ divine (Private) อัปโหลด build.gradle และโฟลเดอร์ src
2. สร้างไฟล์ .github/workflows/build.yml จากในโฟลเดอร์ .github/workflows (Add file → Create new file)
3. Actions → Run workflow รอให้เขียว แล้วดาวน์โหลด divine-jar
4. นำ divine-1.0.0.jar ใส่โฟลเดอร์ mods (ไม่ต้องใช้ GeckoLib)
5. เสกด้วย `/summon divine:divine` หรือ `/give @s divine:divine_spawn_egg`
