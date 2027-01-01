import { Code2, FileText, Image as ImageIcon } from 'lucide-react';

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
        <div className="space-y-2.5 text-center sm:text-left">
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight text-[#121814] dark:text-[#EEF3EF] text-balance">
            What would you like to explore?
          </h1>
          <p className="text-[15px] leading-relaxed text-[#4E5C54] dark:text-[#98A69E] max-w-xl">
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
                className="group text-left p-4 rounded-3xl bg-white dark:bg-[#1C211E] border border-[#DCE3DD] dark:border-[#2A312C] hover:border-[#1B5E4B] dark:hover:border-[#7BD9B3] hover:bg-[#FAFDFB] dark:hover:bg-[#202723] active:scale-[0.99] transition-all flex flex-col justify-between gap-4 min-h-[132px]"
              >
                <div className="w-10 h-10 rounded-2xl bg-[#D3EFE0] dark:bg-[#124838] text-[#1B5E4B] dark:text-[#7BD9B3] flex items-center justify-center shrink-0">
                  <Icon className="w-5 h-5" />
                </div>
                <div className="space-y-1">
                  <p className="font-display text-sm font-semibold text-[#151C18] dark:text-[#ECF1ED]">
                    {item.title}
                  </p>
                  <p className="text-xs leading-relaxed text-[#54625A] dark:text-[#95A39A]">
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
