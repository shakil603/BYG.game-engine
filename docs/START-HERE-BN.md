# BYG 1.1.0 — Custom 2D/3D generation API ও আগের project recovery

**BYG 1.0.0/1.0.1/1.0.2/1.0.3 ইনস্টল থাকলে এই APK তার ওপর update হিসেবে install করুন। Uninstall বা Clear data করবেন না।** Package `com.shakil.byg.editor` এবং BYG-এর একই signing key রাখা হয়েছে। অন্য package-এর আগের অ্যাপ থেকে এটি এখনও স্বাধীন।

## নিজের API দিয়ে 2D image/sprite বা 3D model

1. **Home → Generate 2D / 3D → API setup**। Assets screen থেকেও একই Generate খোলা যায়। 2D ও 3D profile আলাদা বেছে নিন।
2. নিজের service-এর exact generation POST URL, optional model এবং key বসান। Key শুধু masked key field-এ দিন—chat, URL বা mapping JSON-এ নয়। Trusted local HTTP server হলে explicit opt-in এবং **auth: none** লাগবে; key পাঠাতে HTTPS আবশ্যক। Save-এ network call বা খরচ হয় না।
3. **API mapping (JSON)**-এ service documentation অনুযায়ী request template, result pointer, PNG/JPEG/WebP/GLB/glTF/ZIP format, URL/base64/binary delivery এবং প্রয়োজনে job/status GET URL বসান। এটি সব API-এর automatic adapter নয়; শুধু Chat key দিলেই image/model তৈরি হবে না। Full URL-এর final slash ও noncredential API-version/query parameters রাখা হয়; URL-এ credential দেওয়া যায় না।
4. Prompt লিখে **Generate** চাপুন। Prompt/model/body, service, download origin ও সম্ভাব্য খরচ দেখে checkbox-এ অনুমতি দিলে তবেই request যাবে। “Free” declaration-ও BYG যাচাই করা price quote নয়। Agent Mode এই খরচের অনুমতি দেয় না।
5. আসল result private storage-এ validate হয়। **Preview real image / Preview real 3D model** সেই bytes/geometry দেখায়; error হলে অন্য picture/model বসানো হয় না। **Review project import**-এ আবার সম্মতি দিয়ে নতুন `assets/generated/<job-id>/` folder যোগ করুন, অথবা **Save copy to BYG/Imports**। Existing file overwrite হয় না। এটি Photos/Gallery registration নয়। Output-এর commercial/OSS/licence অধিকার নিজের যাচাই করতে হবে।
6. **Job history / Resume**-এ saved asynchronous ID থাকলে নতুন POST না পাঠিয়ে GET দিয়ে resume করা যায়। Mapping/media approval পাল্টালে আরও একটি explicit renewal লাগে; অন্য service/model-এ পুরোনো job নীরবে পাঠানো হয় না। **Stop/Back remote job বা billing বন্ধ করে না**। Job ID ছাড়াই reply হারালে আগে provider account দেখুন; blind paid retry নয়।
7. **Delete local result**-এ আলাদা confirmation আছে—শুধু ওই private result/record মুছে; project import, phone-saved copy, অন্য job/API/chat মুছে না। Uninstall/Clear data করলে private jobs/keys/recovery তথ্য হারাতে পারেন।

বিস্তারিত supported mapping, sample contract ও limits: [Generation API guide](GENERATION-API-1.1.0.md)। কোনো real provider key/paid inference বা physical-phone/GPU test করা হয়নি; local HTTPS/HTTP ও filesystem/widget fixtures পরীক্ষা করা হয়েছে।

## Home থেকে আসল project folder মুছতে

1. আগে project save করে native editor/game window বন্ধ করুন। শুধু Home-এ ফিরে এলেই editor বন্ধ হয় না। চলমান Chat/Agents/asset কাজ Stop করে শেষ হওয়া পর্যন্ত অপেক্ষা করুন।
2. নির্দিষ্ট project-এর **⋯ → Delete project…** চাপুন। Dialog-এ আসল saved folder path দেখে checkbox-এ সম্মতি দিন, তারপর **Move to Trash**। পুরো project folder মূল saved location থেকে সত্যিই সরে যাবে; শুধু Home card লুকাবে না।
3. ফেরাতে Home-এর ওপরের **Workspace options ⋯ → Project Trash — restore / delete permanently** → project → **Restore**। আগের path-এ অন্য file/folder থাকলে সেটি overwrite হবে না; conflict দেখাবে।
4. পুরোপুরি মুছতে একই Trash entry-এর **Delete permanently…**-তে আলাদা confirmation ও checkbox লাগে। এটি undo করা যায় না। মাঝপথে error হলে কিছু file ইতিমধ্যে মুছে যেতে পারে; বাকি অংশ Trash-এ থাকে এবং সেই অবস্থা দেখানো হয়।
5. **Remove from this list** আগের মতো শুধু তালিকা থেকে সরায়—এতে saved file মুছবে না। Exported ZIP/.byg ও অন্য কোথাও রাখা copy-ও আলাদা থাকবে। অন্য project, BYG app-private chat/API settings ও AI backup/journal এই action-এর অংশ নয়। নির্বাচিত project folder-এর ভেতরে নিজের রাখা যে কোনো file অবশ্য পুরো সেই folder-এর অংশ।

Trash project-এর নিজের parent-এর hidden `.byg-project-trash`-এর ভেতরে থাকে, default-এ `BYG/Projects/.byg-project-trash/.../project`। এর automatic expiry নেই; Restore না করা পর্যন্ত file Trash-এ থাকে। Trash encrypted নয়। Custom/আগের Documents project ইচ্ছাকৃতভাবে delete করলে সেই আসল location থেকেই শুধু বাছা folder সরে যায়; অন্যগুলো নিজে থেকে সরানো হয় না। বিস্তারিত [deletion/recovery guide](PROJECT-DELETION-1.0.3.md)।

**Uninstall/Clear data করবেন না**—তাতে private Trash recovery index হারায়। একই signing key-এর এই update-এ সেটা অক্ষত থাকে। ফোনের Photos/Gallery cache/index পরীক্ষা করা হয়নি; সংশোধনটি আসল saved project directory এবং Home action-এর।

## File manager-এ BYG folder

1. BYG খুলুন। Home-এ **Allow access to BYG workspace** চাপুন। Android 11+ হলে সংশ্লিষ্ট special file-access setting বাস্তবে চালু করে অ্যাপে ফিরুন; Android 7–10-এ storage permission দিন।
2. Permission পাওয়ার পর Home সঙ্গে সঙ্গে **Internal storage/BYG** তৈরি/পরীক্ষা করে। তার ভেতর **Projects**, **Imports** ও **Exports** থাকবে—Documents-এর নিচে নয়। সাধারণ primary storage path `/storage/emulated/0/BYG`; ফোন/Android user অনুযায়ী পূর্ণ path আলাদা হতে পারে। Home আসল path দেখায়।
3. Folder তৈরি না হলে বা একই নামে file আগে থেকেই থাকলে প্রকৃত error দেখাবে। কোনো existing file overwrite করে folder বানানো হবে না। Workspace options → **Create / verify BYG folders** দিয়েও পরীক্ষা করা যায়।
4. নতুন 2D/3D project-এর default **BYG/Projects**। `project.godot`, scene, script, icon ও asset আসল ফাইল। Manual archive extraction-এর default **BYG/Imports**। Export-এর system save dialog-এ Android 8+ হলে **BYG/Exports** শুরুর location হিসেবে অনুরোধ করা হয়; Android/OEM picker এবং আপনার নির্বাচিত destination-ই শেষ সিদ্ধান্ত নেয়।
5. আগের **Documents/BYG/Projects**-এর project সরানো বা মুছে দেওয়া হয়নি; সেখানেও read-only discovery করা হয়, এবং আগের registered absolute paths থাকে। আগে বেছে নেওয়া custom workspace-ও অক্ষত। ইচ্ছা হলে Workspace options → **Use Internal storage / BYG workspace** দিয়ে নতুন default বেছে নিন—এটি পুরোনো files সরায় না।

Private chat, API key, settings ও journal public BYG folder-এ দেওয়া হয় না। একই BYG অ্যাপের update-এ সেগুলো থাকে; অন্য অ্যাপের private data/key নিজে থেকে আনা হয় না।

## Native Editor / Settings / About

Native About-এর আসল wordmark asset, About menu/tooltips, Editor/Project Settings titles, detached editor/game/dock windows, version button ও owner header সংশোধিত। **BYG 1.1.0 — SHAKIL, OWNER & DEVELOPER** দেখানোর source পরিবর্তন আছে। এই release-এর native C++-ও নতুন করে compile করতে হয়; কেবল Home/launcher বদলানো নয়।

আপনার সম্পূর্ণ **12-BYG-Slipstream.svg** অপরিবর্তিত: BYG, underline এবং BUILD YOUR GAME একসঙ্গে। Platform bitmap পূর্ণ source-এর faithful render; কোনো crop, redraw, retyping বা recolour নেই। কালো original ink-এর জন্য আলাদা সাদা display backing ব্যবহৃত।

`project.godot`, Godot 3/4 format conversion warning, Godot Physics, আসল documentation/API নাম এবং বাধ্যতামূলক upstream OSS copyright/licence রাখা হয়েছে। এগুলো অ্যাপের branding না বদলানোর প্রমাণ নয়; প্রযুক্তিগত ও আইনগত পরিচয়। Upstream contributor-এর কাজ নিজের বলে দেখানো হয় না।

## Project ও archive

- **Open project.godot folder** দিয়ে compatible local Godot 4 source project খুলুন। Cloud-only URI নয়, project-এর containing local filesystem folder প্রয়োজন।
- সাধারণ Godot source ZIP এবং BYG archive import করা যায়; BYG-only configuration নাম বাধ্যতামূলক নয়। ZIP ও BYG—দুই export-এই official `project.godot` ও editable files থাকে।
- **Files / Archives**: ZIP/BYG Android 7+, এবং bounded 7z/TAR/TAR.GZ/TGZ/GZIP extraction Android 8+। Extracted files সাধারণ ZIP হিসেবেও save করা যায়। Encrypted/RAR/PCK recovery দাবি নেই। [Format matrix](FORMATS.md)।
- Extraction script চালায় না; তবে source project editor-এ খুললে তার plugin চলতে পারে। শুধু trusted project খুলুন। Share করার আগে source text-এ secret আছে কি না দেখুন, asset licence/credits রাখুন।

## আগের প্রয়োজনীয় বৈশিষ্ট্য

বাস্তব native ARM64 2D/3D editor; sample game বা bundled model weights নেই। সহজ provider-neutral Chat, optional custom agents/Team, durable history ও bounded Memory, reviewed/scoped writes, backup/undo/journal, licensed free assets, static 3D preview ও OSS speech থাকে। Agent Mode default OFF; roster বদলালে approval নবায়ন লাগে। Paid/unknown asset, delete/spending/publication আলাদা সিদ্ধান্তের বিষয়।

Offline OSS engine/open voice আলাদা install করতে হবে, অথবা trusted compatible OSS server ব্যবহার করুন। Saved model list মানেই inference permission নয়। Game APK export-এ matching templates ও compatible external tooling প্রয়োজন হতে পারে।

Host test, source compile ও APK check **physical phone test নয়**। আপনার ফোনে install/open, অনুমতির পর root folder, native Editor/About/Settings, actual TTS/provider, GPU/performance আলাদাভাবে যাচাই করতে হবে। গুরুত্বপূর্ণ কাজ backup রাখুন। একই BYG lineage-এর ভবিষ্যৎ update-এর private signing key নিরাপদে রাখতে হবে; Source ZIP-এ private key নেই।
