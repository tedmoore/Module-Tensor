ExtIn : MT_Module {

	var synth, straightOutBus, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_extIn,{
				arg inBus,
				outBus,
				straightOutBus,
				gate = 1,
				pauseGate = 1,
				cb,
				rChanBus;
				var panningStrategy, lpff, reverbMix, manualPan, altOutMix, decayTime, lowGain, midGain, highGain, bStereo, fadeGate;
				var sig, onsetPan, lfoPan, rev, pan, monoSig, stereoSig;//, fadeEnv;
				//0                1     2          3          4          5          6        7        8         9        10
				# panningStrategy, lpff, reverbMix, manualPan, altOutMix, decayTime, lowGain, midGain, highGain, bStereo, fadeGate = In.kr(cb,11);

				// TODO: fadeGate is not currently in use.
				// fadeEnv = EnvGen.kr(Env([0,1,0],[15,15],[4,-4],1),fadeGate);

				monoSig = Mix(In.ar(inBus,ModuleTensor.numChannelsPerBus)) * 0.25;// * fadeEnv;

				stereoSig = [monoSig,Mix(In.ar(rChanBus,ModuleTensor.numChannelsPerBus)) * 0.25];//  * fadeEnv;

				// panning strategy
				lfoPan = LFDNoise1.kr(2) * 0.9;
				onsetPan = Demand.kr(Onsets.kr(FFT(LocalBuf(1024),monoSig)),0,Drand([-1,1],inf));
				pan = Select.kr(panningStrategy,[manualPan,onsetPan,lfoPan]);
				monoSig = Pan2.ar(monoSig,pan);

				sig = SelectX.ar(bStereo.lag(0.1),[monoSig,stereoSig]);

				// LPF
				sig = LPF.ar(sig,lpff);

				// HPF to compensate DC offset
				sig = HPF.ar(sig,25);
				sig = HPF.ar(sig,25);
				sig = HPF.ar(sig,25);

				// british EQ
				sig = LowShelf.ar(sig,80,1,lowGain);
				sig = MidEQ.ar(sig,2500,db:midGain);
				sig = HighShelf.ar(sig,12000,1,highGain);

				// reverb mix
				rev = GVerb.ar(Mix(sig)/2,80,decayTime,0.41,0.19,15,0,-11.dbamp,-13.dbamp,80);
				sig = SelectX.ar(reverbMix,[sig,rev]);
				//sig.poll;
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				Out.ar(outBus,SelectX.ar(altOutMix,[sig,Silent.ar.dup]));
				Out.ar(straightOutBus,SelectX.ar(altOutMix,[Silent.ar.dup,sig]));
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,11);
		straightOutBus = Bus.audio(target.server,ModuleTensor.numChannelsPerBus);

		synth = Synth(\cm_extIn,[\inBus,inBus_,\outBus,outBus_,\straightOutBus,straightOutBus,\cb,cb],target);

		// stereo toggle
		MT_Toggle(
			parent: this,
			identifier: \stereo,
			states: [["Mono"],["Stereo"]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(9),synth)
		);

		// rChanBus
		StaticText(win,Rect(0,0,120,20)).string_("R Chan Bus");

		MT_DragSink(
			parent: this,
			identifier: \rChanBus,
			action: {
				arg ds;
				synth.set(\rChanBus,InputBusAssign.getBusIndex(ds.object[0],ds.object[1]));
			}
		);

		// lpf
		this.addSlider(
			label: \lpff,
			controlSpec: \freq.asSpec,
			action: nil,
			initVal: 20000,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		// lowGain
		this.addSlider(
			label: \lowGain,
			controlSpec: ControlSpec(-15,15),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(6),synth)
		);

		// midGain
		this.addSlider(
			label: \midGain,
			controlSpec: ControlSpec(-15,15),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(7),synth)
		);

		// highGain
		this.addSlider(
			label: \highGain,
			controlSpec: ControlSpec(-15,15),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(8),synth)
		);

		// panning strategy
		MT_PopUpMenu(
			parent: this,
			identifier: \panStrategy,
			items: ["Manual","Onsets","LFO"],
			action: {
				arg pum;
				cb.setAt(0,pum.value);
			}
		);

		// manual pan
		this.addSlider(
			label: \manualPan,
			controlSpec: ControlSpec(-1,1),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		// reverb mix
		this.addSlider(
			label: \reverbMix,
			controlSpec: nil.asSpec,
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		// decay time
		this.addSlider(
			label: \decayTime,
			controlSpec: ControlSpec(0.1,4,\exp),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(5),synth)
		);

		// straight out bus
		this.addGui(
			StaticText().string_("Alt Out Bus").maxHeight_(20);
		);

		this.addGui(
			DragSource().object_(straightOutBus).maxHeight_(20)
		);

		this.addSlider(
			label: \altOutMix,
			controlSpec: nil.asSpec,
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth)
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		win.close;
		straightOutBus.free;
		cb.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
