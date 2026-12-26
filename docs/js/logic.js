// Same calculations as the Android app's domain/ package (GradeConverter, EctsCalculator, ChanceEstimator).

/** Modified Bavarian formula: German grade = 1 + 3 × (Nmax − Nd) / (Nmax − Nmin). */
export function convertGrade(yours, max, min) {
  if ([yours, max, min].some((v) => v === null || Number.isNaN(v))) return { error: 'Enter all three values' };
  if (max <= min) return { error: 'Best grade must be higher than the passing grade' };
  if (yours > max) return { error: "Your grade can't be above the best grade" };
  if (yours < min) return { error: 'Your grade is below the passing grade' };
  const exact = Math.min(4, Math.max(1, 1 + (3 * (max - yours)) / (max - min)));
  // uni-assist cuts after the first decimal (2.37 -> 2.3); epsilon avoids 2.2999 float issues
  const truncated = Math.floor(exact * 10 + 1e-9) / 10;
  return { exact, truncated, band: gradeBand(truncated) };
}

export function gradeBand(g) {
  if (g <= 1.5) return { german: 'sehr gut', english: 'Very good' };
  if (g <= 2.5) return { german: 'gut', english: 'Good' };
  if (g <= 3.5) return { german: 'befriedigend', english: 'Satisfactory' };
  return { german: 'ausreichend', english: 'Sufficient' };
}

/** Germany counts a Bangladeshi bachelor's as 180 ECTS however many years it took (4 years is still 180, not 240). */
export const BACHELOR_ECTS = 180;

/** 160 credits -> 180 ECTS, so 1 credit = 1.125 ECTS. */
export function ectsFactor(totalCredits) {
  if (!(totalCredits > 0)) return null;
  return BACHELOR_ECTS / totalCredits;
}

export function ectsMatch(categories, courses, factor) {
  return categories.map((cat) => {
    const matched = courses.filter((c) => c.categoryId === cat.id).reduce((s, c) => s + c.credits * factor, 0);
    return { category: cat, matched, met: matched + 1e-9 >= cat.required, progress: cat.required <= 0 ? 1 : Math.min(1, matched / cat.required) };
  });
}

export function ectsOverall(matches) {
  const required = matches.reduce((s, m) => s + m.category.required, 0);
  if (required <= 0) return 0;
  const covered = matches.reduce((s, m) => s + Math.min(m.matched, m.category.required), 0);
  return Math.floor((covered / required) * 100);
}

export const LEVELS = {
  NotEligible: { label: 'Not eligible yet', color: 'var(--muted)' },
  Unlikely: { label: 'Unlikely', color: 'var(--danger)' },
  Ambitious: { label: 'Ambitious', color: 'var(--warn)' },
  GoodMatch: { label: 'Good match', color: 'var(--info)' },
  Strong: { label: 'Strong chance', color: 'var(--ok)' },
};

/** Transparent rule-based estimate, not a prediction from real admission data. */
export function estimateChance(profile, competitiveGrade, ieltsMin, germanLevel) {
  const reasons = [];
  if (germanLevel) reasons.push(`Taught in German: you need ${germanLevel}`);
  if (ieltsMin != null && (profile.ielts == null || profile.ielts < ieltsMin)) {
    reasons.push(`Needs IELTS ${ieltsMin} (yours: ${profile.ielts ?? 'none'})`);
    return { score: 0, level: 'NotEligible', reasons };
  }
  let gradeScore = 0.6;
  if (competitiveGrade != null) {
    const diff = competitiveGrade - profile.germanGrade;
    if (diff >= 0.3) reasons.push('Your grade is clearly better than typical admits');
    else if (diff >= 0) reasons.push('Your grade meets the typical level');
    else if (diff > -0.3) reasons.push('Your grade is slightly below the typical level');
    else reasons.push('Your grade is well below the typical level');
    gradeScore = Math.min(1, Math.max(0, 0.6 + diff * 0.5));
  }
  const ectsPct = Math.min(100, Math.max(0, profile.ectsMatchPercent));
  if (profile.ectsMatchPercent < 70) reasons.push('Subject match is low: check required ECTS');
  let score = 0.55 * gradeScore + 0.3 * (ectsPct / 100) + 0.15 * 0.6;
  score += Math.min(profile.workYears, 3) * 0.03;
  if (profile.hasGre) score += 0.04;
  if (profile.hasPublication) score += 0.03;
  if (ieltsMin != null && profile.ielts != null && profile.ielts >= ieltsMin + 1.0) score += 0.02;
  if (profile.ectsMatchPercent < 50) score = Math.min(score, 0.35);
  score = Math.min(1, Math.max(0, score));
  const level = score >= 0.72 ? 'Strong' : score >= 0.58 ? 'GoodMatch' : score >= 0.42 ? 'Ambitious' : 'Unlikely';
  return { score, level, reasons };
}
