"""Business-course catalog for the Learning Lab (metadata only).

Covers the owner's requested tracks: YouTube automation/faceless
channels, Amazon FBA/wholesale, Shopify/dropshipping, eBay/Walmart
reselling, digital marketing/SEO, AI automation, freelancing and
video editing. Lesson titles are original planning summaries; course
content stays with the providers under their own licenses. No course
guarantees income — several tracks (marketplace eligibility,
visibility, payment verification) must be checked before acting.

Importing this module registers its courses into
``learning_catalog.COURSE_INDEX`` so ``LearningLab`` progress tracking,
mastery and weak-lesson detection work for business courses too.
Recommendation ordering still follows the core catalog order;
business-course recommendations arrive with the Phase 6 UI.
"""

from app.core.learning_catalog import COURSE_INDEX, Course, Lesson


def _lessons(*items: tuple[str, str, int]) -> tuple[Lesson, ...]:
    return tuple(Lesson(lesson_id=i, title=t, minutes=m) for i, t, m in items)


BUSINESS_COURSES: tuple[Course, ...] = (
    Course(
        course_id="youtube-automation-faceless",
        title="YouTube Automation — Faceless Channels (Saad Rashid)",
        category="youtube",
        level="beginner",
        source_url="https://www.youtube.com/watch?v=gOd_QxYkOn4",
        skills=("niche-research", "scripting", "ai-voiceover", "thumbnails"),
        lessons=_lessons(
            ("ya-01", "Niche research and USA audience targeting", 60),
            ("ya-02", "Script structure for faceless videos", 60),
            ("ya-03", "AI voiceover production", 45),
            ("ya-04", "Editing, thumbnails and publishing workflow", 60),
            ("ya-05", "Monetization basics and policy risks", 45),
        ),
        license_note="YouTube video; follow reused-content policies.",
    ),
    Course(
        course_id="youtube-creators-academy",
        title="YouTube Creator Academy (Official)",
        category="youtube",
        level="beginner",
        source_url="https://creatoracademy.youtube.com/",
        skills=("channel-setup", "audience-analytics", "monetization-policy"),
        lessons=_lessons(
            ("yc-01", "Channel setup and branding basics", 30),
            ("yc-02", "Planning a sustainable content series", 45),
            ("yc-03", "Reading YouTube Analytics", 45),
            ("yc-04", "Monetization and copyright policies", 45),
        ),
    ),
    Course(
        course_id="hubspot-youtube-marketing",
        title="HubSpot YouTube Marketing Course",
        category="youtube",
        level="beginner",
        source_url="https://academy.hubspot.com/courses/youtube-marketing",
        skills=("youtube-seo", "retention", "channel-growth"),
        lessons=_lessons(
            ("hy-01", "YouTube marketing strategy", 45),
            ("hy-02", "Discoverability and SEO basics", 45),
            ("hy-03", "Audience retention patterns", 45),
            ("hy-04", "Promotion beyond YouTube", 30),
        ),
    ),
    Course(
        course_id="amazon-seller-university",
        title="Amazon Seller University (Official)",
        category="ecommerce-amazon",
        level="beginner",
        source_url="https://sell.amazon.com/learn/seller-university",
        skills=("listings", "pricing", "fba-basics", "amazon-ads"),
        lessons=_lessons(
            ("am-01", "Seller account and listing foundations", 60),
            ("am-02", "Pricing strategy", 45),
            ("am-03", "FBA fulfillment basics", 60),
            ("am-04", "Advertising and account health", 60),
        ),
        license_note="Official Amazon training; check Pakistan eligibility first.",
    ),
    Course(
        course_id="helium10-academy",
        title="Helium 10 Academy — Product & Keyword Research",
        category="ecommerce-amazon",
        level="intermediate",
        source_url="https://www.helium10.com/academy/",
        skills=("product-research", "keyword-research", "listing-optimization"),
        lessons=_lessons(
            ("h10-01", "Product research workflows", 60),
            ("h10-02", "Keyword research for listings", 60),
            ("h10-03", "Listing optimization", 60),
            ("h10-04", "Reading marketplace analytics", 45),
        ),
    ),
    Course(
        course_id="amazon-wholesale-pakistan",
        title="Amazon Wholesale FBA (Learn Easy Pakistan)",
        category="ecommerce-amazon",
        level="beginner",
        source_url="https://learneasy.pk/course/amazon-wholesale-fba-course/",
        skills=("wholesale-model", "supplier-sourcing", "inventory-basics"),
        lessons=_lessons(
            ("aw-01", "Wholesale FBA model overview", 45),
            ("aw-02", "Supplier sourcing basics", 60),
            ("aw-03", "Inventory and order planning", 45),
            ("aw-04", "Listing and launch checklist", 45),
        ),
        license_note="Third-party course listing; verify current terms before use.",
    ),
    Course(
        course_id="shopify-dropshipping",
        title="Shopify Dropshipping University",
        category="ecommerce-shopify",
        level="beginner",
        source_url="https://academy.shopify.com/",
        skills=("store-setup", "product-selection", "dropshipping-basics"),
        lessons=_lessons(
            ("sd-01", "Store setup fundamentals", 60),
            ("sd-02", "Product selection criteria", 60),
            ("sd-03", "Store marketing basics", 45),
            ("sd-04", "From first day to first sale", 45),
        ),
    ),
    Course(
        course_id="spocket-dropshipping-101",
        title="Spocket Academy — Dropshipping 101",
        category="ecommerce-shopify",
        level="beginner",
        source_url="https://site.spocket.co/academy/dropshipping-101-build-your-first-shopify-store",
        skills=("niche-selection", "winning-products", "shopify-store"),
        lessons=_lessons(
            ("sp-01", "Choosing a niche and products", 45),
            ("sp-02", "Building the Shopify store", 60),
            ("sp-03", "Pricing and margins", 45),
            ("sp-04", "Driving first traffic", 45),
        ),
    ),
    Course(
        course_id="ebay-export-academy",
        title="eBay Export Academy & Seller Training",
        category="reselling",
        level="beginner",
        source_url="https://export.ebay.com/en/resources/academy/",
        skills=("listings", "shipping", "international-selling"),
        lessons=_lessons(
            ("eb-01", "Listing fundamentals that convert", 60),
            ("eb-02", "Shipping and handling setup", 45),
            ("eb-03", "Selling internationally", 45),
            ("eb-04", "Account health and growth habits", 45),
        ),
    ),
    Course(
        course_id="walmart-seller-academy",
        title="Walmart Seller Academy",
        category="reselling",
        level="beginner",
        source_url="https://marketplacelearn.walmart.com/academy",
        skills=("marketplace-setup", "listings", "fulfillment"),
        lessons=_lessons(
            ("wm-01", "Marketplace onboarding overview", 45),
            ("wm-02", "Product listing quality", 60),
            ("wm-03", "Fulfillment options", 45),
            ("wm-04", "Certifications and growth resources", 30),
        ),
        license_note="Official Walmart training; verify seller eligibility first.",
    ),
    Course(
        course_id="hubspot-digital-marketing",
        title="HubSpot Digital Marketing Certification",
        category="marketing",
        level="beginner",
        source_url="https://academy.hubspot.com/courses/digital-marketing",
        skills=("seo", "social-media", "email-marketing", "ads-basics"),
        lessons=_lessons(
            ("dm-01", "SEO foundations", 60),
            ("dm-02", "Social media marketing", 45),
            ("dm-03", "Email marketing basics", 45),
            ("dm-04", "Ads and reporting essentials", 60),
        ),
    ),
    Course(
        course_id="google-skillshop",
        title="Google Skillshop — Ads & Analytics",
        category="marketing",
        level="beginner",
        source_url="https://skillshop.withgoogle.com/",
        skills=("google-ads", "google-analytics", "measurement"),
        lessons=_lessons(
            ("gs-01", "Google Ads fundamentals", 60),
            ("gs-02", "Search campaign structure", 60),
            ("gs-03", "Google Analytics essentials", 60),
            ("gs-04", "Measuring what matters", 45),
        ),
    ),
    Course(
        course_id="semrush-seo",
        title="Semrush SEO Essentials",
        category="marketing",
        level="intermediate",
        source_url="https://www.semrush.com/academy/courses/seo-essentials-with-semrush/",
        skills=("keyword-research", "on-page-seo", "technical-seo"),
        lessons=_lessons(
            ("se-01", "Keyword research workflow", 60),
            ("se-02", "On-page optimization", 60),
            ("se-03", "Technical SEO audit basics", 60),
            ("se-04", "Reporting and prioritization", 45),
        ),
    ),
    Course(
        course_id="meta-blueprint",
        title="Meta Blueprint — Facebook & Instagram Marketing",
        category="marketing",
        level="beginner",
        source_url="https://www.facebook.com/business/learn",
        skills=("meta-ads", "instagram-marketing", "whatsapp-business"),
        lessons=_lessons(
            ("mbiz-01", "Meta advertising fundamentals", 60),
            ("mbiz-02", "Instagram marketing basics", 45),
            ("mbiz-03", "WhatsApp Business use cases", 45),
            ("mbiz-04", "Campaign measurement", 45),
        ),
    ),
    Course(
        course_id="ai-automation-n8n",
        title="AI Workflow Automation (n8n / Make / Zapier)",
        category="ai-automation",
        level="intermediate",
        source_url="https://docs.n8n.io/courses/",
        skills=("workflow-automation", "api-connectors", "ai-agents-basics"),
        lessons=_lessons(
            ("aa-01", "Automation triggers and actions", 60),
            ("aa-02", "Connecting APIs safely", 60),
            ("aa-03", "Adding AI steps to workflows", 60),
            ("aa-04", "Approvals, logging and failure handling", 45),
        ),
    ),
    Course(
        course_id="google-ai-essentials",
        title="Google AI Essentials",
        category="ai-automation",
        level="beginner",
        source_url="https://grow.google/intl/en_pk/ai-essentials/",
        skills=("ai-tools", "prompting", "responsible-ai-use"),
        lessons=_lessons(
            ("ga-01", "Everyday AI tools overview", 40),
            ("ga-02", "Prompting for useful answers", 45),
            ("ga-03", "Checking and improving AI output", 45),
            ("ga-04", "Responsible, safe AI use", 30),
        ),
    ),
    Course(
        course_id="freelancing-foundations",
        title="Freelancing Foundations (Upwork / Fiverr)",
        category="freelancing",
        level="beginner",
        source_url="https://www.upwork.com/resources",
        skills=("profile-optimization", "proposals", "client-communication"),
        lessons=_lessons(
            ("fl-01", "Choosing a marketable skill", 45),
            ("fl-02", "Profile and portfolio setup", 60),
            ("fl-03", "Writing proposals that get replies", 60),
            ("fl-04", "Pricing, deadlines and client care", 45),
        ),
    ),
    Course(
        course_id="video-editing-davinci",
        title="DaVinci Resolve — Video Editing Training",
        category="video-editing",
        level="beginner",
        source_url="https://www.blackmagicdesign.com/products/davinciresolve/training",
        skills=("video-editing", "color-basics", "audio-basics", "export"),
        lessons=_lessons(
            ("ve-01", "Editor interface and timeline basics", 75),
            ("ve-02", "Cuts, transitions and titles", 60),
            ("ve-03", "Color page fundamentals", 60),
            ("ve-04", "Audio cleanup and export settings", 60),
        ),
    ),
)

BUSINESS_COURSE_INDEX: dict[str, Course] = {
    course.course_id: course for course in BUSINESS_COURSES
}

# Register into the shared Learning Lab index so progress tracking works.
for _course_id, _course in BUSINESS_COURSE_INDEX.items():
    COURSE_INDEX.setdefault(_course_id, _course)
