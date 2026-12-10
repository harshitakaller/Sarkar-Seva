import { describe, expect, it } from "vitest";
import {
  buildSchemePageUrl,
  cleanSummaryPreview,
  extractDocumentItems,
  extractPortalLinks,
  extractQuickFacts,
  formatSchemeTitle,
  parseApplicationSteps,
  parseBulletPoints,
  translateCategoryLabel,
} from "./readability";

describe("scheme readability helpers", () => {
  it("separates long component and umbrella titles cleanly", () => {
    const parsed = formatSchemeTitle(
      '"Annual Insurance Premium for Boat Owners" under "Financial Assistance for Availing Subsidy Components for the Development of Marine Fisheries"',
    );
    expect(parsed.title).toBe("Annual Insurance Premium for Boat Owners");
    expect(parsed.umbrella).toBe(
      "Financial Assistance for Availing Subsidy Components for the Development of Marine Fisheries",
    );
    expect(parsed.original).toContain("Boat Owners");
  });

  it("cleans colon-separated long umbrella prefixes", () => {
    const parsed = formatSchemeTitle(
      "The West Bengal Incentive Scheme: Reimbursement of Stamp Duty and Registration Fee",
    );
    expect(parsed.title).toBe(
      "Reimbursement of Stamp Duty and Registration Fee",
    );
    expect(parsed.umbrella).toBe("The West Bengal Incentive Scheme");
  });

  it("removes repetitive component echo in summary previews", () => {
    const preview = cleanSummaryPreview(
      'The "Advance/High Skill Training in Coir" Component of the "Development of Coir" Scheme by the Department of Industries and Commerce, Union Territory of Puducherry, aims to enhance the skills of Coir artisans.',
      '"Advance/High Skill Training in Coir" Component of the "Development of Coir" Scheme',
    );
    expect(preview).toMatch(/^By Department of Industries and Commerce/);
    expect(preview).not.toContain("Component of the");

    const introducedPreview = cleanSummaryPreview(
      'The "Advanced Training in Handicrafts" Component of the "Development of Handicrafts" Scheme is introduced by the Department of Industries and Commerce, Union Territory of Puducherry, to provide advanced training.',
      '"Advanced Training in Handicrafts" Component of the "Development of Handicrafts" Scheme',
    );
    expect(introducedPreview).toMatch(/^By Department of Industries/);
    expect(introducedPreview).not.toContain("By is");
  });

  it("splits Step 1 / Step 2 prose into ordered steps", () => {
    const parsed = parseApplicationSteps(
      "Registration Process: Step 1: Visit http://www.scholarships.gov.in/. Step 2: Fill in details and submit.",
    );
    expect(parsed.mode).toBe("steps");
    expect(parsed.items).toEqual([
      "Visit http://www.scholarships.gov.in/.",
      "Fill in details and submit.",
    ]);
  });

  it("splits period-separated documents into checkable items while keeping abbreviations intact", () => {
    expect(
      extractDocumentItems(
        "Birth Certificate/Residence Certificate. Age Proof. Income Certificate issued by SDM.",
      ),
    ).toEqual([
      "Birth Certificate/Residence Certificate",
      "Age Proof",
      "Income Certificate issued by SDM",
    ]);

    expect(
      parseBulletPoints("Stipend of Rs. 2,500 per month. Free hostel stay."),
    ).toEqual(["Stipend of Rs. 2,500 per month.", "Free hostel stay."]);
  });

  it("extracts deterministic quick facts from record fields", () => {
    const facts = extractQuickFacts({
      slug: "ahstc-dc",
      name: '"Advance/High Skill Training in Coir" Component of the "Development of Coir" Scheme',
      category: "Business & Entrepreneurship",
      government_level: "state",
      verification_status: "unverified",
      summary:
        'The "Advance/High Skill Training in Coir" Component of the "Development of Coir" Scheme by the Department of Industries and Commerce, Union Territory of Puducherry, aims to enhance the skills of Coir artisans.',
      benefits:
        "Trainees receive a stipend of ₹2,500 per month. Full course fees are paid.",
      eligibility:
        "Applicant must be a native of Puducherry. Age between 18 to 35 years.",
      application:
        "Step 1: Print the prescribed format. Step 2: Visit the District Industries Centre office. Entries will be made in the application receipt register.",
      documents: "Birth Certificate. Age Proof. Education Certificate.",
      official_url: null,
      dataset_url: "https://example.invalid",
      notice: "Notice",
    });

    expect(facts.department).toContain("Department of Industries and Commerce");
    expect(facts.benefitHighlight).toBe(
      "Trainees receive a stipend of ₹2,500 per month.",
    );
    expect(facts.eligibilityHighlight).toBe(
      "Applicant must be a native of Puducherry.",
    );
    expect(facts.applyMode).toBe("offline");
    expect(facts.documentCount).toBe(3);
  });

  it("handles Hindi danda sentence splits, localized steps, and category labels", () => {
    expect(
      parseBulletPoints(
        "प्रति माह ₹2,500 भत्ता मिलता है। आवास सुविधा उपलब्ध है।",
      ),
    ).toEqual(["प्रति माह ₹2,500 भत्ता मिलता है।", "आवास सुविधा उपलब्ध है।"]);
    expect(
      parseApplicationSteps("चरण 1: पोर्टल खोलें। चरण 2: फॉर्म जमा करें।"),
    ).toEqual({
      mode: "steps",
      items: ["पोर्टल खोलें।", "फॉर्म जमा करें।"],
    });
    expect(translateCategoryLabel("Education & Learning", "hi")).toBe(
      "शिक्षा और अध्ययन",
    );
    expect(translateCategoryLabel("Education & Learning", "kn")).toBe(
      "ಶಿಕ್ಷಣ ಮತ್ತು ಕಲಿಕೆ",
    );
  });

  it("builds direct scheme links and extracts official portal URLs without Kaggle", () => {
    expect(buildSchemePageUrl("ahstc-dc")).toBe(
      "https://www.myscheme.gov.in/schemes/ahstc-dc",
    );
    expect(
      extractPortalLinks([
        "Apply at Https://Scholarships.Gov.In/home, or http://portal.aicte-india.org/apply). Skip https://www.kaggle.com/datasets/jainamgada45/indian-government-schemes and https://www.myscheme.gov.in/schemes/ahstc-dc.",
      ]),
    ).toEqual([
      { url: "https://scholarships.gov.in/home", host: "scholarships.gov.in" },
      {
        url: "http://portal.aicte-india.org/apply",
        host: "portal.aicte-india.org",
      },
    ]);
  });
});
