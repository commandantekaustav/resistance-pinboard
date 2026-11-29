---
name: seo-zero-slop-storytelling
description: >-
  Write SEO-optimized, zero-noise, zero-AI-slop meaningful product stories, founder essays,
  documentation tutorials, and bilingual (English + Bengali) landing pages. Use whenever drafting
  product narratives, README stories, launch posts, or marketing websites that must rank in search
  engines while sounding unmistakably human, concrete, and culturally grounded.
---

# SEO-Optimized Zero-Noise, Zero-AI-Slop Storytelling Skill

This skill enforces editorial discipline across every product story, founder essay, README, and landing page. Good product writing respects the reader's working memory: every sentence must carry a verifiable fact, a lived constraint, or a concrete mechanism.

---

## 1. The Zero-AI-Slop Banlist (Hard Gate)

Before publishing any copy, scan and eliminate **every** instance of these hollow LLM patterns:

- **Banned Buzzwords & Clichés**: `delve`, `tapestry`, `game-changer`, `revolutionize`, `supercharge`, `unleash`, `empower`, `unlock`, `elevate`, `seamless`, `cutting-edge`, `next-gen`, `holistic`, `synergy`, `paradigm shift`, `landscape`, `ever-evolving`, `in today's fast-paced world`, `at the intersection of`, `more than just a`, `not just X, it's Y`, `dive deep`, `journey` (unless literal travel), `beacon`, `testament`.
- **Banned Formatting Slop**:
  - Zero emoji bullet walls (`🚀`, `✨`, `🔥`, `💡` used as decorative list prefixes).
  - No rhetorical filler questions (*"Ever wondered why startups fail?"*).
  - No stacked triple-adjective hype (*"fast, intuitive, and powerful"*). Replace with one measurable fact (*"loads offline from Firestore cache in <50ms"*).
  - No breathless exclamation marks in body copy.

---

## 2. The Five-Beat Meaningful Story Spine

Structure every product story and landing page around five grounded beats:

1. **The Concrete Friction (Lived Constraint)**: Start with a specific, recognizable moment of failure — never an abstract trend. Name the exact numbers, tools, or cognitive walls (e.g., opening a 40-item backlog at 11 PM with executive paralysis; losing ₹85,000 in expired cloud credits; missing a 45-day MSME Sec 43B(h) window).
2. **The Cultural or Intellectual Anchor**: Ground the product's name and philosophy in real history or cognitive science (for **Atisa**, connect to **Atiśa Dīpaṃkara Śrījñāna**, the 11th-century Bengali scholar born in Bikrampur who distilled sprawling, contradictory canons into the 68-verse *Bodhipathapradīpa* — *Lamp for the Path* — so practitioners could take one clear step at a time).
3. **The Mechanism (How It Actually Works)**: Show the exact artifact, rule, or interaction. Prefer specific nouns and numbers (`2-minute micro-start ignition`, `Rank 1–100 RBAC`, `SAC 998433 LUT`, `INR Lakh/Crore runway`) over adjectives.
4. **Verifiable Proof**: Link directly to runnable code, unit tests, APK releases, or open Firestore security rules. Never claim what cannot be inspected.
5. **The Calm Call to Action**: One primary action per viewport (e.g., download the APK, inspect the source, read the Bengali edition). No artificial scarcity, no fake countdowns.

---

## 3. Technical & Semantic SEO Architecture

Every public web page (`docs/index.html`, `docs/bn/index.html`, etc.) must satisfy:

- **Single `<h1>`** containing the primary topic keyword naturally (no keyword stuffing).
- **Title Tag (`<title>`)**: 50–60 characters, front-loaded with product name + core differentiator.
- **Meta Description**: 145–160 characters, concrete value proposition with zero fluff.
- **Canonical & Multilingual Reciprocity**:
  - `<link rel="canonical" href="...">` on every page.
  - Mutual `<link rel="alternate" hreflang="en" href="...">`, `<link rel="alternate" hreflang="bn-IN" href="...">`, and `<link rel="alternate" hreflang="x-default" href="...">`.
- **Structured Data (JSON-LD)**:
  - `SoftwareApplication` schema (`operatingSystem: "Android"`, `applicationCategory: "BusinessApplication"`, `offers.price: "0"`, `downloadUrl`, `inLanguage`).
  - `FAQPage` or `Article` schema where appropriate.
- **Social & Crawl Assets**:
  - Complete Open Graph (`og:title`, `og:description`, `og:type`, `og:url`, `og:locale`) and Twitter Card tags.
  - Valid `sitemap.xml` and `robots.txt` at site root.
- **Sensory-Safe Performance**:
  - Any 3D WebGL canvas must honor `@media (prefers-reduced-motion: reduce)` and degrade gracefully without blocking First Contentful Paint.

---

## 4. Bilingual Bengali (`বাংলা`) Storytelling Standard

When writing Bengali editions for products rooted in Bengal (like **Atisa**):

- Write **idiomatic, literary-modern Bengali (চলিত ভাষা)** — never word-for-word machine translation from English.
- Preserve authentic cultural terminology where it adds depth (e.g., *অতীশ দীপঙ্কর শ্রীজ্ঞান*, *বিক্রমপুর*, *বোধিপথপ্রদীপ*, *পথপ্রদীপ*) while keeping modern technical terms clear and readable (*রানওয়ে*, *ক্লাউড ক্রেডিট*, *কমপ্লায়েন্স*, *ডিপিডিপি আইন ২০২৩*).
- Load proper Bengali web typography (`Noto Serif Bengali` for headings/editorial story + `Hind Siliguri` for crisp UI body + `JetBrains Mono` for tabular `₹` numbers).
- Keep all links, APK download paths, and `hreflang` back-references accurate relative to `/bn/`.

---

## 5. Pre-Publish Audit Procedure

Before finalizing any story, README, or landing page, run the checklist in [references/anti_slop_checklist.md](./references/anti_slop_checklist.md) and confirm:
- Zero matches against the banned AI-slop phrase list.
- Every quantitative claim matches the actual codebase or release artifact.
- Every heading level (`h1` -> `h2` -> `h3`) nests cleanly without skips.
