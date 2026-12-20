import os
import sqlite3
from contextlib import closing
from datetime import UTC, datetime
from pathlib import Path

from app.core.config import get_settings
from app.schemas.learning import CourseResource, LearningProgressRecord, LearningProgressUpdate

# Metadata and public links only. JARVIS never downloads or redistributes course lessons.
COURSES = (
    CourseResource(id="youtube-creator-academy", title="YouTube Creator Academy", provider="YouTube", category="youtube", url="https://creatoracademy.youtube.com/", description="Official creator education, channel growth, policies and monetization.", pricing="free", official=True),
    CourseResource(id="youtube-creators", title="YouTube Creators", provider="YouTube", category="youtube", url="https://www.youtube.com/@YouTubeCreators", description="Official creator tutorials and product updates.", pricing="free", official=True),
    CourseResource(id="youtube-monetization-policy", title="YouTube monetization policy", provider="YouTube Help", category="youtube", url="https://support.google.com/youtube/answer/72851", description="Eligibility and requirements for YouTube Partner Program.", pricing="free", official=True),
    CourseResource(id="vidiq", title="vidIQ Education", provider="vidIQ", category="youtube", url="https://www.youtube.com/@vidIQ", description="Channel research, packaging, SEO and analytics.", pricing="free"),
    CourseResource(id="film-booth", title="Film Booth", provider="Film Booth", category="youtube", url="https://www.youtube.com/@FilmBooth", description="Storytelling, retention and video packaging.", pricing="free"),
    CourseResource(id="amazon-seller-university", title="Amazon Seller University", provider="Amazon", category="amazon", url="https://sell.amazon.com/learn/seller-university", description="Official seller training for listings, fulfillment and account operations.", pricing="free", official=True, region_note="Check current country eligibility and payout requirements."),
    CourseResource(id="amazon-global-selling", title="Amazon Global Selling", provider="Amazon", category="amazon", url="https://sell.amazon.com/global-selling", description="Cross-border selling overview and requirements.", pricing="free", official=True, region_note="Country, entity and payout eligibility varies."),
    CourseResource(id="helium10", title="Helium 10 Education", provider="Helium 10", category="amazon", url="https://www.youtube.com/@Helium10", description="Product research, keywords and listing optimization.", pricing="free"),
    CourseResource(id="jungle-scout", title="Jungle Scout Education", provider="Jungle Scout", category="amazon", url="https://www.youtube.com/@JungleScout", description="Amazon product research and seller education.", pricing="free"),
    CourseResource(id="amzscout", title="AMZScout Amazon Training", provider="AMZScout", category="amazon", url="https://learn.amzscout.net/amazon-trainings", description="Amazon selling and product research training.", pricing="unknown"),
    CourseResource(id="shopify-learn", title="Shopify Learn", provider="Shopify", category="shopify", url="https://www.shopify.com/learn", description="Ecommerce and Shopify store learning resources.", pricing="free", official=True),
    CourseResource(id="shopify-first-sale", title="First Day to First Sale", provider="Shopify", category="shopify", url="https://www.shopify.com/first-sale", description="Beginner ecommerce learning path.", pricing="free", official=True),
    CourseResource(id="ecom-king", title="The Ecom King", provider="The Ecom King", category="shopify", url="https://www.youtube.com/@TheEcomKing", description="Store setup, product research and ecommerce tutorials.", pricing="free"),
    CourseResource(id="davie-fogarty", title="Davie Fogarty", provider="Davie Fogarty", category="shopify", url="https://www.youtube.com/@DavieFogarty", description="Ecommerce brand building and operations.", pricing="free"),
    CourseResource(id="printful-academy", title="Printful Academy", provider="Printful", category="print_on_demand", url="https://www.printful.com/academy", description="Print-on-demand, product design and ecommerce.", pricing="unknown"),
    CourseResource(id="ebay-export-academy", title="eBay Export Academy", provider="eBay", category="reselling", url="https://export.ebay.com/en/resources/academy/", description="Official export seller education.", pricing="free", official=True),
    CourseResource(id="ebay-seller-training", title="eBay Seller Training", provider="eBay", category="reselling", url="https://export.ebay.com/en/resources/seller-training-program/", description="Seller onboarding and marketplace operations.", pricing="free", official=True),
    CourseResource(id="walmart-academy", title="Walmart Marketplace Learn", provider="Walmart", category="reselling", url="https://marketplacelearn.walmart.com/academy", description="Seller academy, onboarding and certifications.", pricing="free", official=True, region_note="Verify seller-country eligibility."),
    CourseResource(id="etsy-handbook", title="Etsy Seller Handbook", provider="Etsy", category="reselling", url="https://www.etsy.com/seller-handbook", description="Seller education for creative products and marketplace operations.", pricing="free", official=True),
    CourseResource(id="hubspot-digital-marketing", title="Digital Marketing Certification", provider="HubSpot Academy", category="marketing", url="https://academy.hubspot.com/courses/digital-marketing", description="Digital marketing foundations.", pricing="free", official=True),
    CourseResource(id="hubspot-content", title="Content Marketing", provider="HubSpot Academy", category="marketing", url="https://academy.hubspot.com/courses/content-marketing", description="Content planning and distribution.", pricing="free", official=True),
    CourseResource(id="semrush-academy", title="Semrush Academy", provider="Semrush", category="seo", url="https://www.semrush.com/academy/", description="SEO, content and paid search education.", pricing="free", official=True),
    CourseResource(id="ahrefs-academy", title="Ahrefs Academy", provider="Ahrefs", category="seo_affiliate", url="https://ahrefs.com/academy", description="SEO and affiliate marketing courses.", pricing="free", official=True),
    CourseResource(id="google-skillshop", title="Google Skillshop", provider="Google", category="marketing", url="https://skillshop.withgoogle.com/", description="Google Ads and Analytics training.", pricing="free", official=True),
    CourseResource(id="meta-blueprint", title="Meta Blueprint", provider="Meta", category="marketing", url="https://www.facebook.com/business/learn", description="Facebook and Instagram marketing education.", pricing="free", official=True),
    CourseResource(id="ahrefs-affiliate", title="Affiliate Marketing Course", provider="Ahrefs", category="seo_affiliate", url="https://ahrefs.com/academy/affiliate-marketing-course", description="Affiliate content and website strategy.", pricing="free", official=True),
    CourseResource(id="upwork-resources", title="Upwork Resources", provider="Upwork", category="freelancing", url="https://www.upwork.com/resources", description="Freelance business and client work resources.", pricing="free", official=True),
    CourseResource(id="fiverr-learn", title="Fiverr Learn", provider="Fiverr", category="freelancing", url="https://learn.fiverr.com/", description="Freelancing and professional skill courses.", pricing="unknown", official=True),
    CourseResource(id="freecodecamp", title="freeCodeCamp", provider="freeCodeCamp", category="freelancing_tech", url="https://www.freecodecamp.org/learn/", description="Free coding and web development curriculum.", pricing="free", official=True),
    CourseResource(id="google-ai-essentials", title="Google AI Essentials", provider="Google", category="ai_automation", url="https://grow.google/intl/en_pk/ai-essentials/", description="Practical AI literacy and prompting.", pricing="unknown", official=True),
    CourseResource(id="deeplearning-ai-prompting", title="AI Prompting for Everyone", provider="DeepLearning.AI", category="ai_automation", url="https://www.deeplearning.ai/courses/ai-prompting-for-everyone/", description="Practical prompt engineering foundations.", pricing="unknown", official=True),
    CourseResource(id="huggingface-agents", title="Hugging Face Agents Course", provider="Hugging Face", category="ai_automation", url="https://huggingface.co/learn/agents-course", description="Agent concepts and implementation.", pricing="free", official=True),
    CourseResource(id="microsoft-agents", title="AI Agents for Beginners", provider="Microsoft", category="ai_automation", url="https://github.com/microsoft/ai-agents-for-beginners", description="Open curriculum for AI agent development.", pricing="free", official=True),
    CourseResource(id="n8n-courses", title="n8n Courses", provider="n8n", category="ai_automation", url="https://docs.n8n.io/courses/", description="Workflow automation and integrations.", pricing="free", official=True),
    CourseResource(id="make-academy", title="Make Academy", provider="Make", category="ai_automation", url="https://academy.make.com/", description="No-code automation learning.", pricing="free", official=True),
    CourseResource(id="zapier-learn", title="Zapier Learn", provider="Zapier", category="ai_automation", url="https://zapier.com/learn", description="Workflow automation basics.", pricing="free", official=True),
    CourseResource(id="davinci-training", title="DaVinci Resolve Training", provider="Blackmagic Design", category="video_editing", url="https://www.blackmagicdesign.com/products/davinciresolve/training", description="Official video editing and color training.", pricing="free", official=True),
    CourseResource(id="canva-design-school", title="Canva Design School", provider="Canva", category="design", url="https://www.canva.com/designschool/", description="Graphic design, thumbnails and visual communication.", pricing="free", official=True),
    CourseResource(id="capcut-resources", title="CapCut Resources", provider="CapCut", category="video_editing", url="https://www.capcut.com/resource", description="Video editing tutorials and resources.", pricing="free"),
    CourseResource(id="investor-gov", title="Investor.gov", provider="US SEC", category="trading_education", url="https://www.investor.gov/", description="Investor education and fraud awareness; education only.", pricing="free", official=True),
    CourseResource(id="finra-investors", title="FINRA Investor Education", provider="FINRA", category="trading_education", url="https://www.finra.org/investors", description="Markets, risk and investing education; education only.", pricing="free", official=True),
    CourseResource(id="saad-rashid-youtube-automation", title="YouTube Automation Full Course", provider="Saad Rashid", category="youtube", url="https://www.youtube.com/watch?v=gOd_QxYkOn4", description="Niche research, USA audience, scripting, thumbnails, voiceovers, editing and monetization.", pricing="free"),
    CourseResource(id="fabio-morena-faceless-youtube", title="Grow a Faceless YouTube Channel", provider="Fabio Morena", category="youtube", url="https://www.youtube.com/watch?v=Bbjv9-00tv0", description="Faceless channel setup, sourcing, editing and growth lessons.", pricing="free"),
    CourseResource(id="think-media", title="Think Media", provider="Think Media", category="youtube", url="https://www.youtube.com/@ThinkMediaTV", description="YouTube growth, video strategy and creator business.", pricing="free"),
    CourseResource(id="creator-insider", title="Creator Insider", provider="YouTube", category="youtube", url="https://www.youtube.com/@creatorinsider", description="Official YouTube creator product and policy updates.", pricing="free", official=True),
    CourseResource(id="youtube-reused-content-policy", title="YouTube Reused Content Policy", provider="YouTube Help", category="youtube", url="https://support.google.com/youtube/answer/1311392", description="Official guidance on reused content and monetization eligibility.", pricing="free", official=True),
    CourseResource(id="hubspot-video-marketing", title="Video Marketing Course", provider="HubSpot Academy", category="youtube", url="https://academy.hubspot.com/courses/video-marketing", description="Video marketing strategy and content distribution.", pricing="free", official=True),
    CourseResource(id="amazon-seller-university-youtube", title="Amazon Seller University Videos", provider="Amazon", category="amazon", url="https://www.youtube.com/@AmazonSellerUniversity", description="Official seller tutorials and marketplace education.", pricing="free", official=True),
    CourseResource(id="amazon-ads-learning-console", title="Amazon Ads Learning Console", provider="Amazon Ads", category="amazon", url="https://advertising.amazon.com/learning-console", description="Sponsored ads and campaign education.", pricing="free", official=True),
    CourseResource(id="shopify-playlists", title="Shopify Learning Playlists", provider="Shopify", category="shopify", url="https://www.youtube.com/@shopify/playlists", description="Shopify tutorials and ecommerce training videos.", pricing="free", official=True),
    CourseResource(id="shopify-dropshipping-course-guide", title="Shopify Dropshipping Course Guide", provider="Shopify", category="shopify", url="https://www.shopify.com/blog/best-dropshipping-courses", description="Guide to dropshipping learning options.", pricing="free", official=True),
    CourseResource(id="spocket-dropshipping-101", title="Dropshipping 101", provider="Spocket", category="shopify", url="https://site.spocket.co/academy/dropshipping-101-build-your-first-shopify-store", description="Niche selection, product research and Shopify store basics.", pricing="free"),
    CourseResource(id="ebay-seller-center", title="eBay Seller Center", provider="eBay", category="reselling", url="https://www.ebay.com/sellercenter", description="Official seller resources, tools and marketplace guidance.", pricing="free", official=True),
    CourseResource(id="walmart-getting-started", title="Walmart Marketplace Getting Started", provider="Walmart", category="reselling", url="https://marketplacelearn.walmart.com/academy/certification/getting-started-on-walmart-marketplace", description="Seller onboarding and marketplace setup.", pricing="free", official=True, region_note="Verify current seller-country eligibility."),
    CourseResource(id="walmart-listing-course", title="Walmart Product Listing Course", provider="Walmart", category="reselling", url="https://marketplacelearn.walmart.com/academy/certification/listing-your-products-on-walmart-marketplace", description="Product listing and optimization training.", pricing="free", official=True),
    CourseResource(id="alison-ebay-selling", title="A Beginner Guide to Selling on eBay", provider="Alison", category="reselling", url="https://alison.com/course/a-beginner-s-guide-to-selling-on-ebay", description="Beginner reselling and eBay marketplace lessons.", pricing="unknown"),
    CourseResource(id="hubspot-email-marketing", title="Email Marketing Certification", provider="HubSpot Academy", category="marketing", url="https://academy.hubspot.com/courses/email-marketing-certification-en", description="Email campaign planning and optimization.", pricing="free", official=True),
    CourseResource(id="hubspot-content-strategy", title="Content Strategy", provider="HubSpot Academy", category="marketing", url="https://academy.hubspot.com/courses/content-strategy", description="Content planning and strategy.", pricing="free", official=True),
    CourseResource(id="hubspot-ecommerce-marketing", title="Ecommerce Marketing", provider="HubSpot Academy", category="marketing", url="https://academy.hubspot.com/courses/ecommerce-marketing", description="Online store marketing and sales strategy.", pricing="free", official=True),
    CourseResource(id="semrush-brian-dean-seo", title="SEO Crash Course with Brian Dean", provider="Semrush Academy", category="seo", url="https://www.semrush.com/academy/courses/semrush-seo-crash-course-with-brian-dean/", description="SEO and search visibility fundamentals.", pricing="free", official=True),
    CourseResource(id="google-search-console", title="Google Search Console", provider="Google", category="seo", url="https://search.google.com/search-console/about", description="Official search performance and indexing learning resources.", pricing="free", official=True),
    CourseResource(id="google-analytics-academy", title="Google Analytics Academy", provider="Google", category="marketing", url="https://analytics.google.com/analytics/academy/", description="Analytics learning and measurement resources.", pricing="free", official=True),
    CourseResource(id="google-ai-skills", title="Google AI Skills", provider="Google", category="ai_automation", url="https://ai.google/learn-ai-skills/", description="AI literacy, generative AI and agent learning resources.", pricing="free", official=True),
    CourseResource(id="google-generative-ai", title="Google Generative AI Learning Path", provider="Google Cloud", category="ai_automation", url="https://www.cloudskillsboost.google/paths/118", description="Generative AI fundamentals and practical learning.", pricing="unknown", official=True),
    CourseResource(id="deeplearning-ai-short-courses", title="DeepLearning.AI Short Courses", provider="DeepLearning.AI", category="ai_automation", url="https://www.deeplearning.ai/short-courses/", description="Practical AI, LLM, agent and application courses.", pricing="free", official=True),
    CourseResource(id="huggingface-learn", title="Hugging Face Learn", provider="Hugging Face", category="ai_automation", url="https://huggingface.co/learn", description="LLMs, datasets, models and machine learning courses.", pricing="free", official=True),
    CourseResource(id="promptfoo-docs", title="Promptfoo Evaluation Guide", provider="Promptfoo", category="ai_automation", url="https://www.promptfoo.dev/docs/", description="Prompt testing, red teaming and evaluation documentation.", pricing="free", official=True),
    CourseResource(id="langfuse-docs", title="Langfuse LLM Observability", provider="Langfuse", category="ai_automation", url="https://langfuse.com/docs", description="LLM tracing, monitoring and evaluation documentation.", pricing="free", official=True),
    CourseResource(id="google-ai-generative-coursera", title="Introduction to Generative AI", provider="Google / Coursera", category="ai_automation", url="https://www.coursera.org/learn/introduction-to-generative-ai", description="Generative AI fundamentals; certificate and full access may be paid.", pricing="unknown"),
    CourseResource(id="coursera-prompt-engineering", title="Generative AI Prompt Engineering for Everyone", provider="Coursera", category="ai_automation", url="https://www.coursera.org/learn/generative-ai-prompt-engineering-for-everyone", description="Prompt engineering fundamentals; access options vary.", pricing="unknown"),
    CourseResource(id="zapier-academy", title="Zapier Academy", provider="Zapier", category="ai_automation", url="https://learn.zapier.com/", description="Workflow automation learning and practical lessons.", pricing="free", official=True),
    CourseResource(id="microsoft-learn", title="Microsoft Learn", provider="Microsoft", category="freelancing_tech", url="https://learn.microsoft.com/training/", description="Technical and professional learning paths.", pricing="free", official=True),
    CourseResource(id="coursera-catalog", title="Coursera Course Library", provider="Coursera", category="business", url="https://www.coursera.org/", description="University and professional courses; free audit availability varies.", pricing="unknown"),
    CourseResource(id="edx-catalog", title="edX Course Library", provider="edX", category="business", url="https://www.edx.org/", description="University and professional courses; free access varies.", pricing="unknown"),
    CourseResource(id="class-central", title="Class Central", provider="Class Central", category="business", url="https://www.classcentral.com/", description="Search and compare online courses from multiple providers.", pricing="free"),
    CourseResource(id="openlearn", title="OpenLearn", provider="The Open University", category="business", url="https://www.open.edu/openlearn/", description="Free business and professional learning resources.", pricing="free", official=True),
    CourseResource(id="saylor-academy", title="Saylor Academy", provider="Saylor Academy", category="business", url="https://www.saylor.org/", description="Free self-paced business and computer science courses.", pricing="free", official=True),
    CourseResource(id="khan-academy-finance", title="Khan Academy Finance and Economics", provider="Khan Academy", category="business", url="https://www.khanacademy.org/economics-finance-domain", description="Finance, economics and mathematics foundations.", pricing="free", official=True),
    CourseResource(id="google-digital-garage", title="Google Digital Garage Resources", provider="Google", category="marketing", url="https://learndigital.withgoogle.com/digitalgarage", description="Digital skills and online business learning resources.", pricing="free", official=True),
    CourseResource(id="sba-learning-platform", title="Small Business Learning Platform", provider="US Small Business Administration", category="business", url="https://www.sba.gov/sba-learning-platform", description="Small business planning and management education; US-focused.", pricing="free", official=True),
    CourseResource(id="cme-institute", title="CME Institute", provider="CME Group", category="trading_education", url="https://www.cmegroup.com/education.html", description="Futures and derivatives education; educational content only.", pricing="free", official=True),
    CourseResource(id="binance-academy", title="Binance Academy", provider="Binance", category="trading_education", url="https://academy.binance.com/", description="Crypto concepts and educational articles; regional rules apply.", pricing="free"),
    CourseResource(id="tradingview-education", title="TradingView Education", provider="TradingView", category="trading_education", url="https://www.tradingview.com/education/", description="Charting and market concepts; education only.", pricing="free"),
    CourseResource(id="davinci-resolve-training", title="DaVinci Resolve Official Training", provider="Blackmagic Design", category="video_editing", url="https://www.blackmagicdesign.com/products/davinciresolve/training", description="Official video editing and color training materials.", pricing="free", official=True),
    CourseResource(id="adobe-learn", title="Adobe Learn", provider="Adobe", category="design", url="https://www.adobe.com/learn", description="Photoshop, Premiere Pro and creative software tutorials.", pricing="free", official=True),
    CourseResource(id="blender-tutorials", title="Blender Tutorials", provider="Blender", category="design", url="https://www.blender.org/support/tutorials/", description="3D design, modeling and animation learning resources.", pricing="free", official=True),
    CourseResource(id="ffmpeg-documentation", title="FFmpeg Documentation", provider="FFmpeg", category="video_editing", url="https://ffmpeg.org/documentation.html", description="Official media processing documentation and guides.", pricing="free", official=True),
    CourseResource(id="google-digital-marketing-course", title="Google Digital Marketing Resources", provider="Google", category="marketing", url="https://grow.google/", description="Digital skills and business learning resources.", pricing="free", official=True),
)


class LearningLabStore:
    def __init__(self, path: str | None = None) -> None:
        self.path = Path(path or get_settings().registry_db_path)
        if not self.path.is_absolute():
            self.path = Path.cwd() / self.path
        self.path.parent.mkdir(parents=True, exist_ok=True)
        with closing(self._connect()) as db:
            db.execute("PRAGMA journal_mode=WAL")
            db.execute("""CREATE TABLE IF NOT EXISTS learning_progress (
                course_id TEXT PRIMARY KEY, status TEXT NOT NULL,
                progress_percent INTEGER NOT NULL, notes TEXT NOT NULL,
                updated_at TEXT NOT NULL)""")
            db.commit()
        if os.name == "posix":
            self.path.chmod(0o600)

    def _connect(self):
        db = sqlite3.connect(self.path, timeout=5.0)
        db.execute("PRAGMA busy_timeout=5000")
        return db

    def list_courses(self, category: str | None = None, query: str | None = None):
        items = list(COURSES)
        if category:
            items = [c for c in items if c.category == category]
        if query:
            needle = query.casefold()
            items = [c for c in items if needle in (c.title + " " + c.provider + " " + c.description).casefold()]
        return items

    def get_progress(self, course_id: str):
        with closing(self._connect()) as db:
            row = db.execute("SELECT course_id,status,progress_percent,notes,updated_at FROM learning_progress WHERE course_id=?", (course_id,)).fetchone()
        return LearningProgressRecord(course_id=row[0], status=row[1], progress_percent=row[2], notes=row[3], updated_at=row[4]) if row else None

    def set_progress(self, course_id: str, payload: LearningProgressUpdate):
        now = datetime.now(UTC).isoformat()
        with closing(self._connect()) as db:
            db.execute("""INSERT INTO learning_progress(course_id,status,progress_percent,notes,updated_at)
                VALUES(?,?,?,?,?) ON CONFLICT(course_id) DO UPDATE SET status=excluded.status,
                progress_percent=excluded.progress_percent, notes=excluded.notes, updated_at=excluded.updated_at""",
                (course_id, payload.status, payload.progress_percent, payload.notes, now))
            db.commit()
        return LearningProgressRecord(course_id=course_id, **payload.model_dump(), updated_at=now)

    def list_progress(self):
        with closing(self._connect()) as db:
            rows = db.execute("SELECT course_id,status,progress_percent,notes,updated_at FROM learning_progress ORDER BY updated_at DESC").fetchall()
        return [LearningProgressRecord(course_id=r[0], status=r[1], progress_percent=r[2], notes=r[3], updated_at=r[4]) for r in rows]


learning_store = LearningLabStore()
