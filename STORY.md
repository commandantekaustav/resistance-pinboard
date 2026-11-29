# A Lamp for the Path: Why We Built Atisa

*Also read in Bengali below — [বাংলা সংস্করণ: পথপ্রদীপ](#পথপ্রদীপ-কেন-আমরা-অতীশ-তৈরি-করলাম)*

---

## 1. The 11:00 PM Wall

If you are building an early-stage, bootstrapped AI startup in India with a neurodivergent brain, the problem is rarely a shortage of ambition. The problem is cognitive fragmentation.

On any Tuesday night, your browser has four open contexts competing for the same working memory: a Jira-style backlog with thirty-seven unprioritized tickets, a spreadsheet trying to reconcile USD LLM API bills against an INR bank balance, a WhatsApp message from your Chartered Accountant asking about `INC-20A` or `Form 26Q` TDS before the 7th of the month, and a nagging thought that your Google Cloud startup credits expire in six weeks.

For a neurodivergent founder, that wall of simultaneous obligations triggers a familiar physiological response: executive paralysis. You stare at the list, open none of it, and lose three hours to guilt. Traditional productivity software makes this worse. It punishes missed days with broken streak counters, flashes red overdue badges that spike anxiety, and assumes every human brain activates on abstract priority labels (`P0`, `P1`, `P2`) rather than current cognitive energy.

We needed a single internal operating system built for how our team actually thinks, ships, and survives in India.

---

## 2. Why "Atisa"

Around 982 CE, in Bikrampur in Bengal, a scholar was born who would become known across Asia as **Atiśa Dīpaṃkara Śrījñāna**.

Atiśa was the senior abbot of Vikramashila, one of the great universities of medieval eastern India. When he was invited across the Himalayas to Tibet at age sixty, he did not arrive to add more noise to an already overwhelming library of conflicting scriptures and fragmented practices. Instead, he composed a compact 68-verse text called the *Bodhipathapradīpa* — **A Lamp for the Path**.

Its genius was structural clarity. Atiśa organized an intimidating expanse of knowledge into clear, sequential stages matched to the practitioner's actual capacity right now, so a student never froze in front of the entire mountain. You did not need to hold the whole canon in your head at once; you only needed enough light to take the next true step.

That is the exact architectural standard we wanted for our startup's internal software.

---

## 3. What We Stripped Out — And What We Built Instead

Atisa OS is an offline-first Android workspace (Kotlin, Jetpack Compose, Firebase Firestore) built directly around peer-reviewed cognitive science and Indian bootstrapped startup realities:

- **Task Initiation Over Backlog Walls**: Instead of showing forty tickets at launch, the Focus screen isolates one task and offers a **2-Minute Micro-Start (`2m Start`)** showing only the single next physical micro-step. Breaking the initiation threshold matters more than staring at a 60-minute estimate.
- **Energy Routing Instead of Guilt**: Following William Dodson's Interest-Based Nervous System model and Spoon Theory, tasks are tagged by cognitive load (`QUICK · <=10m`, `FLOW`, `DEEP`). On a low-energy afternoon, you filter straight to `QUICK · <=10m` and keep shipping.
- **If-Blocked Implementation Intentions**: Grounded in Peter Gollwitzer's behavioral research, every task can carry an `IF BLOCKED -> ...` fallback line visible during active focus blocks so perfectionism never stalls a commit.
- **Zero-Friction Brain-Dump Parking Lot**: Intrusive ideas derail hyperfocus. A single-line Parking Lot bar on the Focus screen captures any thought in under three seconds with zero required fields, then lets you triage it later into a Quick Task or a Compliance checkpoint.
- **Non-Punitive Momentum & Ambient Body-Doubling**: Streaks break and trigger abandonment. Atisa banks cumulative `MOMENTUM` that never resets to zero, and shows a quiet live strip of teammates currently in a focus block for low-pressure virtual body-doubling.
- **Real Hierarchies Without Rigid Enterprise Bloat**: Teams join via self-healing 6-character invite codes (with `0/O` and `1/I` typo normalization) and operate under custom roles (`Rank 1–100`), granular permissions (`canManageOps`, `canManageMembers`, `canDeleteAnyTask`), and a cycle-safe org-chart (`reportsTo`).
- **Indian Bootstrapped AI Survival Tools Built In**: The `Ops` tab tracks bank reserves in Indian Lakh/Crore notation (`₹4.80L`, `₹1.25Cr`), converts USD LLM/GPU bills at a live FX baseline, tracks expiring AWS/GCP/NVIDIA/SISFS cloud credits, flags `Sec 194J / 194C` TDS and **45-day MSME `Sec 43B(h)`** vendor deadlines, and ships a 1-tap **12-item India AI Startup Compliance Pack** covering the **DPDP Act 2023**, **MCA/ROC (`INC-20A`, `ADT-1`, `DIR-3 KYC`)**, **DPIIT Startup India (`Sec 80-IAC`, IP/NDAs)**, and **GST/LUT (`SAC 998433`)**.

We built Atisa so a small, bootstrapped Indian AI team can keep its head clear, protect its runway, stay legally clean, and ship real work every day.

---

## পথপ্রদীপ: কেন আমরা অতীশ তৈরি করলাম

### ১. রাত এগারোটার জট

ভারতে দাঁড়িয়ে নিজস্ব পুঁজিতে (bootstrapped) একটি এআই স্টার্টআপ গড়া, তাও আবার নিউরোডাইভারজেন্ট মন নিয়ে — এখানে সমস্যার মূল কখনোই স্বপ্নের অভাব নয়; আসল সমস্যা হলো মনোযোগের বিচ্ছিন্নতা।

যেকোনো সাধারণ মঙ্গলবার রাতে আপনার সামনে চারটি আলাদা চাপ একসাথে জমে থাকে: সাঁইত্রিশটি অগোছালো টাস্কের তালিকা, ডলারের এআই এপিআই বিল আর টাকার ব্যাংক ব্যালেন্স মেলানোর হিসাব, মাসের ৭ তারিখের আগে `TDS` বা `INC-20A` ফাইল করার জন্য সিএ-র মেসেজ, আর ছয় সপ্তাহের মধ্যে মেয়াদ ফুরিয়ে আসা ক্লাউড ক্রেডিটের দুশ্চিন্তা।

একজন নিউরোডাইভারজেন্ট নির্মাতার মস্তিষ্কে এই জট এক ধরনের স্থবিরতা (executive paralysis) তৈরি করে। প্রচলিত প্রোডাক্টিভিটি অ্যাপগুলো লাল সতর্কবার্তা আর ভেঙে যাওয়া স্ট্রিক দেখিয়ে সেই চাপ আরও বাড়িয়ে দেয়।

### ২. কেন এই নাম — ‘অতীশ’

খ্রিষ্টীয় ৯৮২ অব্দের দিকে বাংলার বিক্রমপুরে জন্মগ্রহণ করেন আচার্য **অতীশ দীপঙ্কর শ্রীজ্ঞান**। বিক্রমশীলা মহাবিহারের এই বাঙালি পণ্ডিত ষাট বছর বয়সে তিব্বতে গিয়ে অসংখ্য জটিল ও ছড়িয়ে থাকা শাস্ত্রের ভিড়ে আরও কোলাহল যোগ করেননি। বরং তিনি রচনা করেছিলেন মাত্র আটষট্টি শ্লোকের এক অনন্য গ্রন্থ — **বোধিপথপ্রদীপ** (*পথের আলো*)।

অতীশের মূল দর্শন ছিল স্বচ্ছতা ও ক্রমবিন্যাস। পুরো পাহাড় একসাথে মাথায় না চাপিয়ে, মানুষের বর্তমান সামর্থ্য অনুযায়ী ঠিক পরের ধাপটি স্পষ্ট করে দেওয়া — যাতে পথচলা কখনো থেমে না যায়।

আমাদের অ্যাপের নাম **অতীশ (Atisa)** রাখার কারণ ঠিক এটাই।

### ৩. একটি শান্ত, স্পষ্ট ওয়েব ও অ্যান্ড্রয়েড ওএস

**অতীশ ওএস** কোনো ভারী কর্পোরেট ড্যাশবোর্ড নয়। এটি অফলাইন-ফার্স্ট অ্যান্ড্রয়েড ওয়ার্কস্পেস, যেখানে রয়েছে:

- **২ মিনিটের সূচনা (`2m Start`)**: বড় কাজের ভয় কাটাতে শুধু প্রথম ছোট পদক্ষেপটি সামনে এনে ১২০ সেকেন্ডের চাপহীন টাইমার।
- **মানসিক শক্তির স্তর অনুযায়ী কাজ (`QUICK · <=10m`, `FLOW`, `DEEP`)**: ক্লান্ত বিকেলে ছোট কাজ আর গভীর মনোযোগের সময়ে মূল প্রকৌশল কাজ আলাদা করে বেছে নেওয়ার সুবিধা।
- **আটকে গেলে বিকল্প পরিকল্পনা (`IF BLOCKED -> ...`)** এবং **৩ সেকেন্ডের ব্রেন-ডাম্প পার্কিং লট**, যাতে নতুন ভাবনা এলে মূল কাজ নষ্ট না হয়।
- **কাস্টম রোল ও পদক্রম (`Rank 1–100`)**: সেলফ-হিলিং ইনভাইট কোড, অর্গ-চার্ট রিপোর্টিং (`reportsTo`) এবং রোল অনুযায়ী নিরাপদ ফায়ারস্টোর নিয়ন্ত্রণ।
- **ভারতীয় এআই স্টার্টআপ অপস**: টাকা (`₹` লাখ/কোটি) ও ডলার (`$`) রানওয়ে হিসাব, এআই কম্পিউট খরচ, ক্লাউড ক্রেডিটের মেয়াদ, `TDS` ও ৪৫ দিনের `MSME Sec 43B(h)` সতর্কতা, এবং এক ট্যাপে **ডিপিডিপি আইন ২০২৩ (DPDP Act 2023)**, **MCA/ROC**, **DPIIT Startup India** ও **GST/LUT (`SAC 998433`)** চেকলিস্ট।

বাংলার প্রাচীন প্রজ্ঞা আর আধুনিক কগনিটিভ সায়েন্সের মেলবন্ধনে তৈরি **অতীশ** — যাতে ছোট দলগুলোও শান্ত মাথায় বড় প্রযুক্তি নির্মাণ করতে পারে।
