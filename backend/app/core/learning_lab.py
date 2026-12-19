import json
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
