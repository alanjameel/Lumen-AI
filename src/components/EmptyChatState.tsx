import { Code2, FileText, Image as ImageIcon, Sparkles } from 'lucide-react';

interface StarterPrompt {
  id: string;
  title: string;
  subtitle: string;
  prompt: string;
  actionType: 'prompt' | 'pdf' | 'image';
  icon: typeof Code2;
}

const STARTER_PROMPTS: StarterPrompt[] = [
  {
    id: 'starter_code',
    title: 'Explain a concept with examples',
    subtitle: 'Compare Kotlin Coroutines Flow with StateFlow using a concise example',
    prompt:
      'Explain the difference between Kotlin Flow and StateFlow in Jetpack Compose, with a concise code example showing best practices.',
    actionType: 'prompt',
    icon: Code2,
  },
  {
    id: 'starter_pdf',
    title: 'Summarize a PDF document',
    subtitle: 'Attach a PDF up to 15 MB to extract key takeaways and answer questions',
    prompt:
      'Attach a PDF and I will summarize the main findings, key numbers, and action items.',
    actionType: 'pdf',
    icon: FileText,
  },
  {
    id: 'starter_photo',
    title: 'Analyze a photo or whiteboard',
    subtitle: 'Snap or pick an image to transcribe notes, diagrams, or code',
    prompt: '',
    actionType: 'image',
    icon: ImageIcon,
  },
];

interface EmptyChatStateProps {
  onSelectPrompt: (prompt: string) => void;
  onTriggerPdfPicker: () => void;
  onTriggerImagePicker: () => void;
}

export function EmptyChatState({
  onSelectPrompt,
  onTriggerPdfPicker,
  onTriggerImagePicker,
}: EmptyChatStateProps) {
  return (
    <div className="flex-1 flex flex-col items-center justify-center px-4 py-10">
      <div className="w-full max-w-2xl space-y-8">
        <div className="space-y-3 text-center sm:text-left">
          <div className="w-14 h-14 rounded-2xl ios-glass-strong flex items-center justify-center mx-auto sm:mx-0">
            <Sparkles className="w-6 h-6 text-[#007AFF] dark:text-[#4EA8FF]" />
          </div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight text-[#0E1420] dark:text-[#F2F6FC] text-balance">
            What would you like to explore?
          </h1>
          <p className="text-[15px] leading-relaxed text-[#526074] dark:text-[#9AA8BC] max-w-xl mx-auto sm:mx-0">
            Ask anything by text or voice, attach photos from your camera or gallery, or drop in a PDF for instant Q&amp;A.
          </p>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
          {STARTER_PROMPTS.map((item) => {
            const Icon = item.icon;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => {
                  if (item.actionType === 'prompt') {
                    onSelectPrompt(item.prompt);
                  } else if (item.actionType === 'pdf') {
                    onTriggerPdfPicker();
                  } else {
                    onTriggerImagePicker();
                  }
                }}
                className="group text-left p-4 rounded-3xl ios-glass hover:bg-white/80 dark:hover:bg-[#1B253A]/78 hover:border-[#007AFF]/45 dark:hover:border-[#4EA8FF]/45 active:scale-[0.99] transition-all flex flex-col justify-between gap-4 min-h-[136px]"
              >
                <div className="w-10 h-10 rounded-2xl bg-[#007AFF]/12 dark:bg-[#38A0FF]/20 text-[#007AFF] dark:text-[#5CB0FF] flex items-center justify-center shrink-0">
                  <Icon className="w-5 h-5" />
                </div>
                <div className="space-y-1">
                  <p className="font-display text-sm font-semibold text-[#0E1420] dark:text-[#F0F4FA]">
                    {item.title}
                  </p>
                  <p className="text-xs leading-relaxed text-[#526074] dark:text-[#9AA8BC]">
                    {item.subtitle}
                  </p>
                </div>
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
}
