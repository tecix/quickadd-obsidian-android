import * as positioning from "./src/utils/insertionPositioning";
import { placeAtNoteBodyStart, placeAfterLine, sectionEndPosition } from "./src/formatters/helpers/orderedCaptureInsertion";
import { prepareCapture, surroundCapture } from "./src/utils/capturePlacement";
import { blockquoteSeparator } from "./src/utils/noteContentInsertion";
import * as fs from "fs";

function withLastLineEnded(c: string) { return c.length > 0 && !c.endsWith("\n") ? c + "\n" : c; }

function place(file: string, payloadText: string, j: any, target: string | null, task: boolean): string {
  const payload = prepareCapture(payloadText);
  if (j.prepend) return surroundCapture(payload, withLastLineEnded(file)).content;
  const ia = j.insertAfter;
  if (ia && ia.enabled) {
    const targetLines = positioning.toTargetLines(target!);
    const lines = file.split("\n");
    const { start, end } = positioning.findInsertAfterRange(lines, targetLines);
    if (start === -1) {
      if (!ia.createIfNotFound) return "ERROR";
      const p2 = surroundCapture(payload, `${target}\n`);
      if ((ia.createIfNotFoundLocation ?? "top") === "bottom") {
        const note = withLastLineEnded(file);
        return surroundCapture(p2, note + blockquoteSeparator(note, p2.content)).content;
      }
      return placeAtNoteBodyStart(p2, file, true).content;
    }
    let pos: number;
    if (ia.insertAtEnd) pos = sectionEndPosition({ lines, anchorLine: start, lastAnchorLine: end, considerSubsections: !!ia.considerSubsections, fileContent: file, text: payload.content });
    else pos = positioning.findInsertAfterPositionWithBlankLines(lines, end, file, ia.blankLineAfterMatchMode ?? "auto");
    return placeAfterLine(payload, file, pos, task).content;
  }
  return placeAtNoteBodyStart(payload, file).content;
}

const cases = JSON.parse(fs.readFileSync(process.argv[2], "utf8"));
const out = cases.map((c: any) => place(c.file, c.payload, c.choice, c.target, !!c.choice.task));
fs.writeFileSync(process.argv[3], JSON.stringify(out));
