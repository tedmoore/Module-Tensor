AmpMod : MT_Module {
	var <synth, cb;

	*initClass {
		StartUp.defer{
			SynthDef(\ampMod_4Chan,{
				arg inBus, outBus, gate = 1, pauseGate = 1, cb;
				var sig, freq, depth;
				# freq, depth = In.kr(cb,2);
				sig = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				sig = sig * SinOsc.ar(freq,0,depth/2,1-(depth/2));
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = [sig[0],sig[1],Silent.ar,Silent.ar];
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus, outBus, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,2);

		synth = Synth(\ampMod_4Chan,[\inBus,inBus,\outBus,outBus,\cb,cb],target);

		// freq gui
		this.addSlider(\freq,ControlSpec(0.5,3000,\exp),nil,25,true,synthParamTarget:SynthParamTarget(cb.subBus(0),synth));

		this.addSlider(\depth,ControlSpec(0,1),nil,0,true,synthParamTarget:SynthParamTarget(cb.subBus(1),synth));

		this.finishGUI;

		action.(this);
	}

	free {
		synth.set(\gate,0);
		cb.free;
		win.close;
		this.removeAssignmentsFromHIDManager;
	}


	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
