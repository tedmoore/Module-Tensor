QuNeoPadModes {
	const <normal = \normal;
	const <inverted = \inverted;
	const <noteOnOnly = \noteOnOnly;
	const <inactive = \inactive;
}

QuNeoDataTypes {
	const <noteOn = \noteOn;
	const <noteOff = \noteOff;
	const <pressure = \pressure;
	const <x = \x;
	const <y = \y;
}

QuNeoModes : QuNeoDataTypes {
	const <play = \play;
	const <setPadModes = \setPadModes;
}

QuNeoParser {
	classvar getNextPadMode, padCCParams;
	var id, mode, padModes, toQuneo, dummy;

	save {
		^this.getPadModes;
	}

	load {
		arg arr;
		if(arr.notNil){
			padModes = arr;
		}{
			"% array passed is nil".format(thisMethod).warn;
		};
	}

	*initClass {

		padCCParams = [QuNeoDataTypes.pressure,QuNeoDataTypes.x,QuNeoDataTypes.y];

		getNextPadMode = IdentityDictionary.new;
		getNextPadMode[QuNeoPadModes.normal]     = QuNeoPadModes.inverted;
		getNextPadMode[QuNeoPadModes.inverted]   = QuNeoPadModes.noteOnOnly;
		getNextPadMode[QuNeoPadModes.noteOnOnly] = QuNeoPadModes.inactive;
		getNextPadMode[QuNeoPadModes.inactive]   = QuNeoPadModes.normal;

	}

	*new {
		arg id, isDummy;
		^super.new.init(id,isDummy);
	}

	init {
		arg id_, isDummy;

		dummy = isDummy;

		id = id_;

		mode = QuNeoModes.play;
		padModes = QuNeoPadModes.inactive.dup(16).dup(4);

		if(dummy.not,{
			toQuneo = MIDIOut.newByName("QUNEO","QUNEO");
		});

		this.showPadModes;
	}

	noteOn {
		arg vel, num, chan, src;
		case
		{num < 16}{
			this.sendDataToHIDManager("/quneo/pad%/note".format(num).asSymbol,QuNeoDataTypes.noteOn,1,num);
		}
		{num == 16}{this.setMode(QuNeoModes.noteOn)}
		{num == 18}{this.setMode(QuNeoModes.pressure)}
		{num == 20}{this.setMode(QuNeoModes.x)}
		{num == 22}{this.setMode(QuNeoModes.y)}
		{num == 26}{this.setMode(QuNeoModes.play)}
		{num == 25}{this.setMode(QuNeoModes.setPadModes)};
	}

	noteOff {
		arg vel, num, chan, src;
		if(num < 16){
			this.sendDataToHIDManager("/quneo/pad%/note".format(num).asSymbol,QuNeoDataTypes.noteOff,0,num);
		};
	}

	cc {
		arg val, num, chan, src;
		var pad, param, hidAddress;
		if(num < 48){
			pad = (num/3).floor.asInteger;
			param = padCCParams[num % 3];
			hidAddress = "/quneo/pad%/%".format(pad,param).asSymbol;
			this.sendDataToHIDManager(hidAddress,param,val/127,pad);
		};
	}

	setMode {
		arg mode_;
		mode = mode_;
		this.showPadModes;
	}

	getPadMode {
		arg p;
		^padModes[HIDManager.moduleTensor.currentLayer][p];
	}

	sendDataToHIDManager {
		arg hidAddress, quneoDataType, value, padNum;

		if((mode == QuNeoModes.setPadModes) && (quneoDataType == QuNeoDataTypes.noteOn)){
			this.advancePadMode(padNum);
		}{

			/*
			make sure that the mode is on 'play' meaning that it should pass all note types through, or
			that the mode aligns with the type of message that it is so that if the quneo should only
			be passing one kind of message through (x, y, pressure, or noteOns) that and only that will pass through
			*/
			if((mode == QuNeoModes.play) || (quneoDataType == mode)){

				quneoDataType.switch(
					QuNeoDataTypes.noteOn,{
						this.sendNoteToHIDManager(hidAddress,value,padNum);
					},
					QuNeoDataTypes.noteOff,{
						this.sendNoteToHIDManager(hidAddress,value,padNum);
					},
					QuNeoDataTypes.pressure,{
						HIDManager.dataFromHID(hidAddress,value,HIDManager.cc);
					},
					QuNeoDataTypes.x,{
						HIDManager.dataFromHID(hidAddress,value,HIDManager.cc);
					},
					QuNeoDataTypes.y,{
						HIDManager.dataFromHID(hidAddress,value,HIDManager.cc);
					},
					{ "% QuNeoDataType % not recognized".format(thisMethod,quneoDataType).throw }
				);
			};
		};
	}

	sendNoteToHIDManager{
		arg hidAddress, value, padNum;
		var padMode = this.getPadMode(padNum);
		padMode.switch(
			QuNeoPadModes.normal,{
				HIDManager.dataFromHID(hidAddress,value,HIDManager.midiNote);
			},
			QuNeoPadModes.inverted,{
				HIDManager.dataFromHID(hidAddress,1 - value,HIDManager.midiNote);
			},
			QuNeoPadModes.noteOnOnly,{
				if(value == 1){
					HIDManager.dataFromHID(hidAddress,value,HIDManager.midiNote);
				};
			},
			QuNeoPadModes.inactive,{
				"this pad is inactive".postln;
			},
			{ "% QuNeoPadModes % not recognized".format(thisMethod,padMode).throw }
		);
	}

	setPadGreen {
		arg pad;
		if(dummy.not,{
			toQuneo.noteOn(0,pad*2,127);
			toQuneo.noteOn(0,(pad*2)+1,0);
		});
	}

	setPadRed {
		arg pad;
		if(dummy.not,{
			toQuneo.noteOn(0,pad*2,0);
			toQuneo.noteOn(0,(pad*2)+1,127);
		});
	}

	setPadYellow {
		arg pad;
		if(dummy.not,{
			toQuneo.noteOn(0,pad*2,127);
			toQuneo.noteOn(0,(pad*2)+1,24);
		});
	}

	setPadWhite {
		arg pad;
		if(dummy.not,{
			toQuneo.noteOff(0,pad*2,0);
			toQuneo.noteOff(0,(pad*2)+1,0);
		});
	}

	advancePadMode {
		arg pad;
		var current = padModes[HIDManager.moduleTensor.currentLayer][pad];
		padModes[HIDManager.moduleTensor.currentLayer][pad] = getNextPadMode[current];
		this.updatePadColorFromMode(pad);
	}

	updatePadColorFromMode {
		arg pad;
		var pm = padModes[HIDManager.moduleTensor.currentLayer][pad];
		pm.switch(
			QuNeoPadModes.normal,     {this.setPadGreen(pad)},
			QuNeoPadModes.inverted,   {this.setPadYellow(pad)},
			QuNeoPadModes.noteOnOnly, {this.setPadRed(pad)},
			QuNeoPadModes.inactive,   {this.setPadWhite(pad)},
			{
				Error("% Pad Mode: % not recognized".format(pm)).throw;
			}
		);
	}

	showPadModes {

		padModes[HIDManager.moduleTensor.currentLayer].do{
			arg v, i;
			v.switch(
				QuNeoPadModes.normal,     {this.setPadGreen(i)},
				QuNeoPadModes.inverted,   {this.setPadYellow(i)},
				QuNeoPadModes.noteOnOnly, {this.setPadRed(i)},
				QuNeoPadModes.inactive,   {this.setPadWhite(i)}
			);
		};
	}

	hidePadModes {
		16.do({
			arg i;
			this.setPadWhite(i);
		});
	}

	getPadModes {
		^padModes;
	}

	setPadModes {
		arg array;
		padModes = array;
	}
}