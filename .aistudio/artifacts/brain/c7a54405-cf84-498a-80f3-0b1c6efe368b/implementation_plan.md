# মারফতি সংগঠন — সম্পূর্ণ সিস্টেম ও এপিআই অডিট, ফিক্স এবং ডায়াগনস্টিকস পরিকল্পনা

সংগঠনের বর্তমান সকল সিস্টেম, প্রবেশ স্ক্রিন, ফায়ারবেস সেবা, এআই চ্যাট, মেসেজিং, অডিও/ভিডিও কল এবং ছবি আপলোড পাইপলাইন সম্পূর্ণভাবে যাচাই করে চিহ্নিত ত্রুটিগুলো সমাধান ও একটি লাইভ **সিস্টেম ও এপিআই ডায়াগনস্টিকস** স্ক্রিন যুক্ত করার পরিকল্পনা।

---

## User Review & Critical Decisions

> [!IMPORTANT] আপনার নির্ধারিত সিদ্ধান্তসমূহ (Phase 1 থেকে চূড়ান্ত):
> - **প্রবেশ স্ক্রিন বিন্যাস**: ইমেইল/পাসওয়ার্ড লগইন, নতুন অ্যাকাউন্ট এবং **Google দিয়ে প্রবেশ** বাটন প্রথম স্ক্রিনের ওপরের অংশেই একসাথে দৃশ্যমান থাকবে, যাতে স্ক্রল না করেই সব প্রবেশ পদ্ধতি চোখে পড়ে।
> - **মেসেজিং ও কল সিস্টেম**: Stream Chat/Video কনফিগারেশন ও অডিও কল রুমের ত্রুটি সংশোধন করার পাশাপাশি, Stream সংযোগ বা অন্য সদস্যের Stream সিঙ্ক অসম্পূর্ণ থাকলেও **Firestore ভিত্তিক ১:১ সরাসরি চ্যাট (ছবি পাঠানোসহ)** স্বয়ংক্রিয় ফলব্যাক হিসেবে সক্রিয় থাকবে।
> - **লাইভ এপিআই ও সিস্টেম ডায়াগনস্টিকস**: অ্যাপের ভেতরেই একটি **সিস্টেম ও এপিআই স্বাস্থ্য যাচাই** স্ক্রিন যুক্ত করা হবে যেখান থেকে Firebase Auth, Firestore, Realtime Database, App Check, Gemini Hydrogen, Ollama API, Stream এবং ImgBB সব এক ট্যাপে লাইভ পরীক্ষা করা যাবে।

> [!NOTE] তৃতীয় পক্ষের এপিআই কী (AI Studio Secrets):
> - **Gemini 4 Hydrogen** Firebase AI Logic + App Check দিয়ে চলে — এর জন্য কোনো আলাদা Gemini API Key লাগে না।
> - **Ollama**, **Stream Chat/Video** এবং **ImgBB** লাইভ চালু রাখতে AI Studio-এর **Secrets প্যানেলে** `OLLAMA_API_KEY`, `STREAM_API_KEY`, `STREAM_APP_ID`, `STREAM_API_SECRET` এবং `IMGBB_API_KEY` নির্ধারিত থাকা প্রয়োজন (অ্যাপের ডায়াগনস্টিকস প্যানেল কোন কী অনুপস্থিত তা সাথে সাথে স্পষ্ট বাংলায় দেখাবে)।

---

## 1. Overview & Core Concept

- **What It Does**: পূর্ববর্তী অডিটে চিহ্নিত ৪টি বাস্তব সমস্যা সমাধান করে এবং পুরো অ্যাপে পূর্ণাঙ্গ স্বচ্ছতা আনে:
  1. **প্রবেশ ও নিবন্ধন স্ক্রিন সংস্কার**: উপরে একসাথে Google Sign-In কুইক বাটন ও ইমেইল/পাসওয়ার্ড ফর্ম, ইমেইল সাইন-আপের সময় প্রোফাইল অনবোর্ডিং স্ক্রিন ফ্ল্যাশ হওয়ার রেস-কন্ডিশন দূর করা এবং ভেরিফিকেশন রিফ্রেশের পর ব্যাজ তাৎক্ষণিকভাবে হালনাগাদ করা।
  2. **মেসেজিং ও অডিও/ভিডিও কল ফিক্স + ফলব্যাক**: Stream Chat v7-এর বিল্ট-ইন স্টেট/অফলাইন সেশন স্থিতিশীল করা, Stream Video অডিও কলের `"audio_room"` ব্যাকস্টেজ ত্রুটি সরিয়ে `"default"` রুম টাইপে ক্যামেরা অফ মোডে নির্ভরযোগ্য অডিও কল চালু করা এবং Firestore ১:১ চ্যাট (ছবি সংযুক্তিসহ) সরাসরি হাব থেকে ব্যবহারযোগ্য করা।
  3. **ছবি আপলোড পাইপলাইন শক্তিশালীকরণ**: উচ্চ-মেগাপিক্সেল ফোনের ছবিতে মেমোরি ক্র্যাশ (`OutOfMemoryError`) রোধে টু-পাস ডাউনস্যাম্পলিং এবং পোর্ট্রেট/ল্যান্ডস্কেপ ছবি ঘূর্ণন (EXIF Orientation) ঠিক করা।
  4. **লাইভ সিস্টেম ও এপিআই ডায়াগনস্টিকস**: প্রোফাইল ও অ্যাডমিন প্যানেল থেকে প্রাপ্য লাইভ হেলথ চেক স্ক্রিন।
- **Target Audience / Persona**: সংগঠনের সকল সদস্য, রক্তদাতা, স্বেচ্ছাসেবক এবং সুপার অ্যাডমিন / অ্যাডমিনগণ।
- **Key Value**: প্রথমবার অ্যাপ খুলেই বিভ্রান্তি ছাড়াই ইমেইল বা Google দিয়ে প্রবেশ, ব্যর্থতাহীন মেসেজিং/কলিং, ঝকঝকে ছবি আপলোড এবং অ্যাডমিনের হাতে প্রতিটি এপিআই-এর লাইভ অবস্থা যাচাইয়ের সুবিধা।

---

## 2. User Experience & Visual Design

- **Key User Flows**:
  - **প্রবেশ প্রবাহ**: ব্যবহারকারী অ্যাপ খুললেই কমপ্যাক্ট সংগঠন ব্যানারের নিচেই এক নজরে **Google দিয়ে তাৎক্ষণিক প্রবেশ** কার্ড এবং সাথেই **ইমেইল লগইন / নতুন অ্যাকাউন্ট তৈরি** ট্যাব দেখতে পান। নতুন অ্যাকাউন্ট তৈরিতে নাম, মোবাইল, ইমেইল ও পাসওয়ার্ড দিলে ব্যাকগ্রাউন্ডে সরাসরি প্রোফাইল ও ডিরেক্টরি তৈরি হয়ে হোম স্ক্রিনে প্রবেশ করে (অযথা অনবোর্ডিং স্ক্রিন ফ্ল্যাশ না করে)।
  - **বার্তা ও কল প্রবাহ**: "বার্তা ও গ্রুপ কল" হাবের "সচল চ্যাট" ও "সদস্য খুঁজুন" ট্যাব Stream সংযোগ সক্রিয় থাকলে Stream Chat খোলে, আর Stream কী অনুপস্থিত বা সংযোগ বিচ্ছিন্ন থাকলে সাথে সাথেই Firestore রিয়েল-টাইম ১:১ চ্যাট তালিকা ও মেসেজ পর্দা খোলে — যাতে কোনো সদস্যকে "অপেক্ষায়" আটকে থাকতে না হয়। গ্রুপ কল ট্যাব থেকে ভিডিও ও অডিও কল উভয়ই `"default"` রুমে সংযুক্ত হয়।
  - **সিস্টেম ডায়াগনস্টিকস প্রবাহ**: অ্যাডমিন প্যানেল বা প্রোফাইল স্ক্রিন থেকে "সিস্টেম ও এপিআই যাচাই" স্ক্রিনে প্রবেশ করে ব্যবহারকারী বা অ্যাডমিন প্রতিটি সেবার অবস্থা (সক্রিয় / কী অনুপস্থিত / ত্রুটি), রেসপন্স সময় (ms) এবং "সব পরীক্ষা করুন" বাটনে লাইভ টেস্ট চালাতে পারেন।
- **Visual Identity & Theme**:
  - *Aesthetic Direction*: বিদ্যমান **পান্না সবুজ (Emerald Green) ও উষ্ণ হাতির দাঁত (Warm Ivory)** এমবসড Material 3 নকশা অক্ষুণ্ণ থাকবে।
  - *Color Palette & Mood*: প্রধান পান্না (`primary`), উষ্ণ স্বর্ণালী অ্যাকসেন্ট (`secondary`), নরম ক্রিম সারফেস (`background` / `surface`), এবং সফল (`primaryContainer`), সতর্ক (`tertiaryContainer`) ও ত্রুটি (`errorContainer`) স্ট্যাটাস পিল।
  - *Typography & Layout*: `Hind Siliguri` + `Noto Serif Bengali` ফন্ট পেয়ারিং, পরিমিত 8dp গ্রিড প্যাডিং, ন্যূনতম 48dp টাচ টার্গেট এবং ইমোজি-মুক্ত প্রাঞ্জল বাংলা লেবেল।
- **Interactive Feedback & Motion**:
  - প্রতিটি ডায়াগনস্টিক কার্ডে লাইভ স্পিনার, শেষ পরীক্ষার সময় ও বিস্তারিত উত্তর দেখা যাবে; ইমেইল ভেরিফিকেশন রিফ্রেশে তাৎক্ষণিক ব্যাজ আপডেট ও স্ন্যাকবার ফিডব্যাক পাওয়া যাবে।

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1 — Stream + Firestore ডুয়াল চ্যাট কৌশল**:
  - *Chosen Approach*: প্রাথমিক রিয়েল-টাইম UI হিসেবে Stream Chat বজায় রাখা এবং অনুপস্থিত কনফিগারেশন বা আনসিঙ্কড সদস্যের ক্ষেত্রে স্বয়ংক্রিয়ভাবে Firestore `conversations` / `messages` স্ক্রিনে রাউট করা।
  - *Why*: `STREAM_API_SECRET` না থাকলে বা কোনো সদস্য এখনো Stream-এ লগইন না করে থাকলে শুধু Stream-এর ওপর নির্ভর করলে চ্যাট সম্পূর্ণ বন্ধ থাকে। Firestore ফলব্যাক থাকায় ১:১ মেসেজিং ও ছবি পাঠানো সবসময় সচল থাকে।
  - *Alternatives Considered*: শুধু Stream-এর ত্রুটি দেখিয়ে চ্যাট বন্ধ রাখা — এটি ব্যবহারকারীর অভিজ্ঞতা নষ্ট করে।
- **Decision 2 — অডিও কলের রুম টাইপ (`default` বনাম `audio_room`)**:
  - *Chosen Approach*: ভিডিও এবং অডিও উভয় গ্রুপ কলের জন্য Stream Video-এর `default` কল টাইপ ব্যবহার করে অডিও কলের শুরুতে ক্যামেরা নিষ্ক্রিয় (`setEnabled(false)`) রাখা।
  - *Why*: Stream-এর `audio_room` টাইপের জন্য ড্যাশবোর্ডে আলাদা ব্যাকস্টেজ ও স্পিকার রোল কনফিগারেশন লাগে, যা সাধারণ কলিংয়ে ব্যর্থতা তৈরি করে। `default` টাইপে অডিও-অনলি এবং ভিডিও উভয়ই সরাসরি চলে।
  - *Alternatives Considered*: `audio_room` বজায় রাখা — বাড়তি সার্ভার সেটআপ ছাড়া সাধারণ সদস্যদের কলে ঢোকা ব্যর্থ হয়।
- **Decision 3 — অ্যামবেডেড সিস্টেম ডায়াগনস্টিকস ও মেমোরি-নিরাপদ ছবি আপলোড**:
  - *Chosen Approach*: Android-এর বিল্ট-ইন `ExifInterface` ও দুই ধাপের `inSampleSize` ডিকোডিং যুক্ত করা এবং প্রতিটি ব্যাকএন্ড সেবার জন্য নন-ডেস্ট্রাক্টিভ লাইভ পিং প্রদান করা।
  - *Why*: আধুনিক ফোনের ১২–৫০ মেগাপিক্সেল ছবি সরাসরি ডিকোড করলে `OutOfMemoryError` হয় এবং পোর্ট্রেট ছবি ৯০ ডিগ্রি ঘুরে যায়; আর লাইভ ডায়াগনস্টিকস ছাড়াই এপিআই ত্রুটি ধরা কঠিন।
  - *Alternatives Considered*: বাহ্যিক ইমেজ প্রসেসিং লাইব্রেরি যোগ করা — APK আকার না বাড়িয়ে নেটিভ Android API-ই যথেষ্ট।

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

- **Architecture & Component Diagram**:

```text
┌──────────────────────────────────────────────────────────────────────────┐
│                        MainAppShell & Auth Gate                          │
│  ┌────────────────────────────────────────────────────────────────────┐  │
│  │ AuthScreen (Top: Google Quick CTA + Email Login / Create Tabs)    │  │
│  │   • Reactive EmailVerification state & race-free signup profile   │  │
│  └──────────────────────────────────┬─────────────────────────────────┘  │
│                                     ▼                                    │
│  ┌────────────────────────────────────────────────────────────────────┐  │
│  │ Messaging & Calls Hub                                             │  │
│  │   ├─ Stream Connected ──► Stream Channels & Chat / Default Calls  │  │
│  │   │                        (Audio = "default" + Camera Muted)     │  │
│  │   └─ Stream Fallback  ──► Firestore 1:1 Conversations & Chat UI   │  │
│  └────────────────────────────────────────────────────────────────────┘  │
│                                                                          │
│  ┌──────────────────────────────┐  ┌──────────────────────────────────┐  │
│  │ Hardened Image Uploader      │  │ Live System & API Diagnostics    │  │
│  │  • inSampleSize downsampling │  │  • Auth + App Check token check  │  │
│  │  • EXIF rotation correction  │  │  • Firestore & RTDB live ping    │  │
│  │  • OOM-safe JPEG compress    │  │  • Gemini Hydrogen & Ollama ping │  │
│  └──────────────────────────────┘  │  • Stream & ImgBB config/health  │  │
│                                    └──────────────────────────────────┘  │
└──────────────────────────────────────────────────────────────────────────┘
```

- **Data Model & State**:
  - নতুন কোনো Firestore কালেকশন বা রুল পরিবর্তনের প্রয়োজন নেই — বিদ্যমান `conversations`, `messages`, `calls`, `organizations/marfoti_sangathan`, `aiUsage`, `users` এবং Realtime Database-এর `presence` ও `botStatus` ব্যবহার করা হবে।
  - ডায়াগনস্টিকসের জন্য ইন-মেমরি `DiagnosticServiceResult` স্টেট (সেবার নাম, বর্তমান অবস্থা: `PENDING`/`CHECKING`/`HEALTHY`/`WARNING`/`ERROR`, বিস্তারিত বাংলা বার্তা ও ল্যাটেন্সি মিলিসেকেন্ড)।
  - ইমেল ভেরিফিকেশনের জন্য `AuthViewModel`-এ রিঅ্যাক্টিভ `isEmailVerified` `StateFlow`, যা `refreshEmailVerification()` সম্পন্ন হওয়ার সাথে সাথে আপডেট হবে।

- **Interactive Component & State Mapping**:
  - **AuthScreen Top Bar & Tabs**: `onGoogleSignInClicked` এবং `signInWithEmailAndPassword` / `createUserWithEmailAndPassword` দুটিই স্ক্রিনের ওপরের কার্ডে থাকবে; `attemptAutoSignIn` চলাকালে স্প্ল্যাশ ঝলক কমাতে ছোট ইনলাইন ইন্ডিকেটর বা দ্রুত সমাধান ব্যবহার করা হবে; সাইন-আপে `completeRegistration` ব্যর্থ হলে স্পষ্ট ত্রুটি দেখানো হবে এবং সফল না হওয়া পর্যন্ত অযথা অনবোর্ডিং ফ্ল্যাশ এড়ানো হবে।
  - **Messages & Calls Hub + Fallback Screen**: "সচল চ্যাট" ট্যাব Stream কানেক্টেড থাকলে `ChannelsScreen`, অন্যথায় `MainViewModel.conversations` দেখায়; "সদস্য খুঁজুন" ট্যাবে ক্লিকে প্রথমে Stream চ্যানেল খোলার চেষ্টা করবে এবং ব্যর্থ বা ডিসকানেক্টেড হলে স্বয়ংক্রিয়ভাবে Firestore `openOrStartConversation` চালু করে Firestore চ্যাট স্ক্রিনে নিয়ে যাবে (ছবি আপলোডসহ)।
  - **Group Call Screen**: `StreamVideo.instance().call(type = "default", id = callId)` ব্যবহার করে ভিডিও বা অডিও মোড অনুযায়ী `call.camera.setEnabled(isVideo)` ও `call.microphone.setEnabled(true)` প্রয়োগ করবে এবং `onLeave` / `DisposableEffect` নিরাপদ কো-রুটিন বা লঞ্চ স্কোপে `call.leave()` চালাবে।
  - **SystemDiagnosticsScreen**: অ্যাডমিন ও প্রোফাইল থেকে নেভিগেবল; "সব পরীক্ষা চালান" এবং প্রতিটি সেবার পাশে আলাদা "পরীক্ষা করুন" বাটন থাকবে।

- **Key Sequences & Integrations**:
  1. *Image Upload Pipeline*: `Photo Picker URI` -> `BitmapFactory.Options(inJustDecodeBounds = true)` -> `inSampleSize` ক্যালকুলেশন -> স্ট্রিম ডিকোড -> `ExifInterface` অরিয়েন্টেশন রোটেশন -> সর্বোচ্চ `1280px` স্কেলিং -> `< 900KB` JPEG কম্প্রেশন -> `ImgBB HTTPS POST`।
  2. *Diagnostics Verification Pipeline*: Auth session check -> `FirebaseAppCheck.getInstance().getAppCheckToken(false)` -> Firestore `organizations/marfoti_sangathan` `get()` -> RTDB `.info/connected` one-shot listener -> `MarfatAiRouter` সংক্ষিপ্ত হেলথ প্রম্পট -> `OllamaAiService` `/models` + চ্যাট এন্ডপয়েন্ট রিচ্যাবিলিটি -> `StreamSessionManager` কনফিগ ও `StreamConnectionState` -> `ImgBB` API কী + নেটওয়ার্ক রিচ্যাবিলিটি।
