// Callsign profanity check. Mirrors myproject/.../ProfanityFilter.java (which
// re-checks on save) — keep the two word lists in sync.
//
// STRONG words are blocked anywhere in the name, even with separators between
// letters. SHORT words are only blocked as a whole word, because they hide
// inside ordinary names (Cassie, Bass, Hancock, Dickens, Ashton). Names are
// split into words at separators, digits, and camelCase, so "ass_dpu",
// "dick123" and "BigDick" are still blocked.
const STRONG = [
  'fuck', 'f*ck', 'fvck', 'shit', 'sh*t', 'bitch', 'b*tch', 'cunt', 'c*nt',
  'pussy', 'p*ssy', 'nigger', 'nigga', 'n*gger', 'n*gga', 'faggot', 'f*ggot',
  'bastard', 'whore', 'wh*re', 'slut', 'sl*t', 'retard', 'twat', 'wanker',
  'bollocks', 'asshole', 'dickhead',
]

const SHORT = new Set([
  'fuk', 'sht', 'ass', 'arse', 'dick', 'd*ck', 'cock', 'c*ck', 'fag', 'piss', 'prick',
])

export function containsProfanity(text) {
  if (!text || !text.trim()) return false

  const squashed = text.toLowerCase().replace(/[^a-z0-9*]/g, '')
  if (STRONG.some(word => squashed.includes(word))) return true

  const spaced = text
    .replace(/([a-z])([A-Z])/g, '$1 $2')       // camelCase -> camel Case
    .replace(/([A-Za-z])([0-9])/g, '$1 $2')    // dick123 -> dick 123
    .replace(/([0-9])([A-Za-z])/g, '$1 $2')    // 123dick -> 123 dick
  return spaced.toLowerCase().split(/[^a-z*]+/).some(word => SHORT.has(word))
}
