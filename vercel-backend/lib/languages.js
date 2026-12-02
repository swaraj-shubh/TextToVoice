// Single source of truth for languages (mirrors the Java backend's Language enum).
// Only languages supported by BOTH sarvam-translate:v1 and bulbul:v4-flash. Female voices only; the first
// voice is the default. Pa/ta/ml/od borrow female personas from other languages (Sarvam accepts them).
const L = (code, name, nativeName, ...voices) => ({ code, name, nativeName, voices, defaultVoice: voices[0] });

export const LANGUAGES = [
  L('en-IN', 'English', 'English', 'sanchita_en_companion', 'neha_en_customer', 'shalini_en_companion', 'simran_en_customer', 'aparna_en_companion'),
  L('hi-IN', 'Hindi', 'हिन्दी', 'ritu_hi_conversation', 'kavya_hi_conversational', 'simran_hi_conversation', 'shreya_hi_conversational'),
  L('bn-IN', 'Bengali', 'বাংলা', 'roopa_bn_conversational'),
  L('gu-IN', 'Gujarati', 'ગુજરાતી', 'pooja_gu_customer', 'pooja_gu_conversational'),
  L('kn-IN', 'Kannada', 'ಕನ್ನಡ', 'suchitra_kn_narration', 'chaitra_kn_narration', 'chaitra_kn_conversation'),
  L('ml-IN', 'Malayalam', 'മലയാളം', 'shalini_enhi_companion', 'simran_enhi_companion', 'ishita_enhi_companion'),
  L('mr-IN', 'Marathi', 'मराठी', 'neha_mr_narration', 'rupali_mr_stories', 'ishita_mr_conversational'),
  L('od-IN', 'Odia', 'ଓଡ଼ିଆ', 'shalini_enhi_companion', 'ishita_enhi_companion', 'simran_enhi_companion'),
  L('pa-IN', 'Punjabi', 'ਪੰਜਾਬੀ', 'shalini_enhi_companion', 'ishita_enhi_companion', 'simran_enhi_companion'),
  L('ta-IN', 'Tamil', 'தமிழ்', 'pooja_te_conversation', 'kavitha_te_narration', 'shalini_enhi_companion'),
  L('te-IN', 'Telugu', 'తెలుగు', 'pooja_te_conversation', 'kavitha_te_conversation', 'kavitha_te_narration'),
];

export const findLanguage = (code) => LANGUAGES.find((l) => l.code === code);
