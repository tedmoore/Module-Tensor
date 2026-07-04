MT_LevelSliders : StateSaver {

	visible {
		arg bool;
		win.center;
		win.visible_(bool);
	}

}

MT_InputLevelSliders : MT_LevelSliders {
	classvar <nInputs = 8;
	var <recordToggles, <cb, <synth, <outbus, <group, hpfNBs;

	*initClass {
		StartUp.defer{
			SynthDef(\MT_InSynth,{
				arg outbus, cb;
				var sig = SoundIn.ar((0..(nInputs-1)));
				var dbAdj, hpFreq;

				# dbAdj, hpFreq = In.kr(cb,2);

				sig = sig * In.kr(dbAdj,nInputs).dbamp;

				// 18 db per 8va
				sig = HPF.ar(sig,hpFreq);
				sig = HPF.ar(sig,hpFreq);
				sig = HPF.ar(sig,hpFreq);

				sig = sig.dup(ModuleTensor.numChannelsPerBus).flop.flatten;
				Out.ar(outbus,sig);
			}).add;
		}
	}

	*new {
		arg target, addAction, parent;
		^super.new.init(target, addAction, parent);
	}

	init {
		arg target, addAction, parent_;

		parent = parent_;
		identifier = 'inputLevelSliders';
		parent.addSaveItem(identifier,this);

		group = Group(target,addAction);

		win = Window("Input Levels",Rect(0,0,400,400)).userCanClose_(false);
		cb = Bus.control(group.server,nInputs*2);
		recordToggles = Array.newClear(nInputs);
		hpfNBs = Array.newClear(nInputs);
		outbus = Bus.audio(group.server,nInputs*ModuleTensor.numChannelsPerBus);

		synth = Synth(\MT_InSynth,[\outbus,outbus,\cb,cb],group);

		win.layout = HLayout();

		// input sliders
		nInputs.collect{
			arg i;
			var sl = MT_Slider(
				parent:this,
				label:"In:%".format(i),
				controlSpec:ModuleTensor.volumeControlSpec,
				action:nil,
				initVal:0,
				initAction:true,
				layout:'vert',
				synthParamTarget:SynthParamTarget(cb.subBus(i),synth)
			).isStateLoadable_(false);

			recordToggles[i] = MT_Toggle(
				parent:this,
				identifier: "recordToggle%".format(i).asSymbol,
				states:[
					["Rec",Color.black,Color.yellow],
					["Rec",Color.black,Color.red]
				],
				action: {},// in order to not show the warning...
				synthParamTarget: nil
			).isStateLoadable_(false);

			hpfNBs[i] = MT_NumberBox(
				parent: this,
				label: \HP18,
				controlSpec: ControlSpec(10,200,\exp),
				action: nil,
				initVal: 80,
				initAction: true,
				synthParamTarget: SynthParamTarget(cb.subBus(nInputs + i),synth)
			);

			win.layout.add(VLayout(
				sl,
				sl.createAssignmentButton,
				hpfNBs[i],
				hpfNBs[i].createAssignmentButton,
				recordToggles[i]
			));
		};
	}
}

MT_OutputLevelSliders : MT_LevelSliders{
	classvar cb_size;
	var <recordToggles, <cb, <synth, <group;

	*initClass {

		cb_size = ModuleTensor.numChannelsPerBus + 2;

		StartUp.defer{
			SynthDef(\MT_OutSynth,{
				arg inbus, cb;
				var sig, vol0, vol1, masterVol, masterMuteGate;

				sig = In.ar(inbus,ModuleTensor.numChannelsPerBus);

				# vol0, vol1, masterVol, masterMuteGate = In.kr(cb,cb_size);

				sig = sig * [vol0,vol1].dbamp;
				sig = sig * masterVol.dbamp;
				sig = sig * masterMuteGate.lag(0.03);

				Out.ar(0,sig);
			}).add;
		}
	}

	*new {
		arg parent, identifier, target, addAction, inbus;
		^super.new.init(parent, identifier, target, addAction, inbus);
	}

	init {
		arg parent_, identifier_, target, addAction, inbus;

		parent = parent_;
		identifier = identifier_;
		parent.addSaveItem(identifier,this);

		group = Group(target,addAction);

		cb = Bus.control(group.server,cb_size);
		win = Window("Output Levels",bounds:Rect(0,0,400,400)).userCanClose_(false);
		recordToggles = Array.newClear(ModuleTensor.numChannelsPerBus);

		synth = Synth(\MT_OutSynth,[\inbus,inbus,\cb,cb],group);

		win.layout = HLayout();

		ModuleTensor.numChannelsPerBus.do{
			arg i;
			var sl = MT_Slider(
				parent: this,
				label:"Out:%".format(i).asSymbol,
				controlSpec:ModuleTensor.volumeControlSpec,
				action:{
					arg  sl;
					cb.setAt(i,sl.value);
				},
				initVal:0,
				initAction:true,
				layout:'vert',
				synthParamTarget:SynthParamTarget(cb.subBus(i),synth)
			).isStateLoadable_(false);

			recordToggles[i] = MT_Toggle(
				parent: this,
				identifier: "recordToggle%".format(i).asSymbol,
				states:[
					["Rec",Color.black,Color.yellow],
					["Rec",Color.black,Color.red]
				],
				action: {}, // in order to not show the warning...
				synthParamTarget:SynthParamTarget()
			).isStateLoadable_(false);

			win.layout.add(
				VLayout(
					sl,
					sl.createAssignmentButton,
					recordToggles[i]
				)
			);
		};
	}
}