ProteusMod : MT_Module {

	var <synth;

	*initClass {
		StartUp.defer {
			SynthDef(\MT_ProteusMod,{
				arg inbus, outbus, gate = 1, pauseGate = 1;
				var sig = Proteus.ar(In.ar(inbus,ModuleTensor.numChannelsPerBus),id:['left','right']);
				sig = sig * PauseFreeGate(gate,pauseGate);
				Out.ar(outbus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;
		var tones = SelectFiles(File.realpath(ProteusMod.class.filenameSymbol).dirname+/+"Proteus_Tone_Packs",['json'],nil);

		this.connectWithParent(parent_);

		synth = Synth(\MT_ProteusMod,[\inbus,inBus_,\outbus,outBus_],target);

		MT_PopUpMenu(
			parent: this,
			identifier: "tone",
			items: tones.collect{arg t; PathName(t).fileNameWithoutExtension},
			action: {
				arg pum;
				this.loadModel(tones[pum.value.asInteger]);
			}
		);

		this.finishGUI;

		this.loadModel(tones[0]);

		action.(this);
	}

	loadModel {
		arg path;
		Proteus.loadModel(synth,'left', path);
		Proteus.loadModel(synth,'right',path);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}